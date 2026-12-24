#!/usr/bin/env python3
"""Build a bounded kana -> English index from CMUdict. No runtime network/model.

Approximate Japanese loanword pronunciations; this is not a translation dictionary.
CMUdict's license must accompany the generated assets (see CI).
"""
import re
import sys
from collections import defaultdict
from pathlib import Path

# Each pair is (kana base vowel, penalty). Long marks and sokuon are folded at lookup.
VOWELS = {
    "AA": (("a",0),("o",1)), "AE": (("a",0),("ya",1),("e",2)),
    "AH": (("a",0),("o",1),("u",2)), "AO": (("o",0),("a",2)),
    "AW": (("a",0),), "AY": (("a",0),), "EH": (("e",0),),
    "ER": (("a",0),("e",1),("u",2)), "EY": (("e",0),),
    "IH": (("i",0),), "IY": (("i",0),), "OW": (("o",0),),
    "OY": (("o",0),), "UH": (("u",0),), "UW": (("u",0),),
}
TAIL = {"AW":"う","AY":"い","OY":"い","EY":"","OW":""}
ROWS = {
    "": "あ い う え お", "K":"か き く け こ", "G":"が ぎ ぐ げ ご",
    "S":"さ し す せ そ", "Z":"ざ じ ず ぜ ぞ",
    "T":"た てぃ とぅ て と", "D":"だ でぃ どぅ で ど",
    "N":"な に ぬ ね の", "HH":"は ひ ふ へ ほ", "F":"ふぁ ふぃ ふ ふぇ ふぉ",
    "B":"ば び ぶ べ ぼ", "V":"ば び ぶ べ ぼ", "P":"ぱ ぴ ぷ ぺ ぽ",
    "M":"ま み む め も", "R":"ら り る れ ろ", "L":"ら り る れ ろ",
    "SH":"しゃ し しゅ しぇ しょ", "ZH":"じゃ じ じゅ じぇ じょ",
    "CH":"ちゃ ち ちゅ ちぇ ちょ", "JH":"じゃ じ じゅ じぇ じょ",
    "TH":"さ し す せ そ", "DH":"ざ じ ず ぜ ぞ",
    "W":"わ うぃ う うぇ うぉ", "Y":"や い ゆ いぇ よ",
}
ROWS = {k:dict(zip("aiueo", v.split())) for k,v in ROWS.items()}
CODA = dict(zip(
    "B CH D DH F G HH JH K L M N NG P R S SH T TH V W Y Z ZH".split(),
    "ぶ ち ど ず ふ ぐ ふ じ く る む ん んぐ ぷ る す しゅ と す ぶ う い ず じゅ".split()
))
PALATAL = {"K":"き","G":"ぎ","S":"し","Z":"じ","T":"ち","D":"ぢ","N":"に","HH":"ひ","B":"び","P":"ぴ","M":"み","R":"り","L":"り","F":"ふ","V":"び"}
MAX_VARIANTS = 8

def fold(kana):
    return kana.replace("ー","").replace("っ","").replace("ゔ","ぶ")

def syllable(cons, vowel):
    for base, cost in VOWELS[vowel]:
        if base=="ya":
            if cons in PALATAL:
                yield PALATAL[cons]+"ゃ"+TAIL.get(vowel,""),cost
            elif not cons:
                yield "や"+TAIL.get(vowel,""),cost+1
            continue
        if cons.endswith("+Y"):
            lead=PALATAL.get(cons[:-2])
            if lead:
                kana=lead+dict(a="ゃ",i="",u="ゅ",e="ぇ",o="ょ")[base]
                yield kana+TAIL.get(vowel,""),cost
            continue
        if cons not in ROWS:
            continue
        kana=ROWS[cons][base]
        yield kana+TAIL.get(vowel,""),cost
        if vowel=="EY":
            yield kana+"い",cost+1
        if vowel=="OW":
            yield kana+"う",cost+1
        if cons=="T" and base=="i":
            yield "ち",cost+1
        if cons=="D" and base=="i":
            yield "じ",cost+1

def pronunciations(phonemes):
    phones=[re.sub(r"[012]$","",p) for p in phonemes]
    # Rhotic schwa followed by a vowel: camera -> ka-me-ra, etc.
    phones=[q for i,p in enumerate(phones) for q in (["EH","R"] if p=="ER" and i+1<len(phones) and phones[i+1] in VOWELS else [p])]
    best={0:{"":0}}
    def add(pos, prefix, cost):
        bucket=best.setdefault(pos,{})
        if cost<bucket.get(prefix,999):
            bucket[prefix]=cost
    for i in range(len(phones)):
        variants=sorted(best.get(i,{}).items(), key=lambda x:(x[1],x[0]))[:MAX_VARIANTS]
        p=phones[i]
        nextp=phones[i+1] if i+1<len(phones) else ""
        next2=phones[i+2] if i+2<len(phones) else ""
        options=[]
        if p in VOWELS:
            options.extend((i+1,k,c) for k,c in syllable("",p))
        elif p in CODA:
            if p in PALATAL and nextp=="Y" and next2 in VOWELS:
                options.extend((i+3,k,c) for k,c in syllable(p+"+Y",next2))
            if nextp in VOWELS:
                options.extend((i+2,k,c) for k,c in syllable(p,nextp))
                if nextp=="AH" and next2 in ("M","N") and p in ROWS:
                    options.append((i+2,ROWS[p]["o"],0))
                # R/L after unstressed schwa: apple -> appuru; support syllabic consonants.
                if nextp=="AH" and next2 in ("L","M","N"):
                    options.append((i+2,CODA[p],1))
            else:
                options.append((i+1,CODA[p],0))
                if p=="M":
                    if nextp in ("P","B"):
                        options=[(i+1,"ん",0),(i+1,"む",1)]
                    else:
                        options.append((i+1,"ん",1))
                if p=="R" and i>0 and phones[i-1] in VOWELS:
                    options.append((i+1,"",0))
                    if phones[i-1] in ("EH","IH","IY"):
                        options.append((i+1,"あ",1))
        for prefix,cost in variants:
            for pos,k,c in options:
                add(pos,prefix+k,cost+c)
    return sorted(best.get(len(phones),{}).items(),key=lambda x:(x[1],x[0]))[:MAX_VARIANTS]

def build(src, dst):
    pairs=defaultdict(dict)
    words=set()
    for line in Path(src).open(encoding="utf-8"):
        line=line.split("#",1)[0].strip()
        if not line: continue
        word,*phones=line.split()
        word=re.sub(r"\(\d+\)$","",word)
        if not re.fullmatch("[a-z]{3,24}",word): continue
        for reading,cost in pronunciations(phones):
            key=fold(reading)
            if not 3<=len(key)<=24: continue
            if cost>3: continue
            old=pairs[key].get(word,999)
            if cost<old: pairs[key][word]=cost
            words.add(word)
    count=0
    with Path(dst).open("w",encoding="utf-8",newline="\n") as out:
        for key, matches in sorted(pairs.items()):
            for word,cost in sorted(matches.items(),key=lambda x:(x[1],len(x[0]),x[0]))[:12]:
                print(key,word,cost,sep="\t",file=out)
                count+=1
    print(f"Pronunciation index: {len(words)} English spellings, {len(pairs)} readings, {count} rows")
    return len(words),count

if __name__=="__main__":
    build(sys.argv[1],sys.argv[2])
