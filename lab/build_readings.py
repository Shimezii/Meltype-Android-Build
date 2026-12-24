#!/usr/bin/env python3
"""Build a bounded kana -> English index from CMUdict. No runtime network/model.

Approximate Japanese loanword pronunciations; this is not a translation dictionary.
CMUdict's license must accompany the generated assets (see CI).
"""
import re
import sys
from collections import defaultdict
from pathlib import Path

# Base vowel options for stressed (1/2) vowels: (kana base vowel, penalty).
# Long marks and sokuon are folded at lookup.
VOWELS = {
    "AA": (("a",0),("o",1)), "AE": (("a",0),("ya",1),("e",2)),
    "AH": (("a",0),("o",1),("u",2)), "AO": (("o",0),("a",2)),
    "AW": (("a",0),), "AY": (("a",0),), "EH": (("e",0),),
    "ER": (("a",0),("e",1),("u",2)), "EY": (("e",0),),
    "IH": (("i",0),), "IY": (("i",0),), "OW": (("o",0),),
    "OY": (("o",0),), "UH": (("u",0),), "UW": (("u",0),),
}
# Expanded options ONLY for unstressed (stress == "0") weak vowels to capture
# conventional Japanese loanword readings (e.g. message, storage, monitor, license).
WEAK_VOWELS = {
    "AH": (("a",0),("e",1),("o",1),("i",1),("u",2)),
    "IH": (("i",0),("e",1)),
    "ER": (("a",0),("e",1),("u",2)),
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
MAX_VARIANTS = 14
MAX_ROWS_PER_READING = 16

E_SUFFIXES = ("age", "ence", "ense", "ent", "ment", "ness", "less", "el", "et", "em", "en")

def fold(kana):
    return kana.replace("ー","").replace("っ","").replace("ゔ","ぶ")

def split_phone(raw):
    if raw and raw[-1] in "012":
        return raw[:-1], raw[-1]
    return raw, ""

def vowel_options(vowel, stress, prefer_e=False, prefer_o=False):
    opts = dict(WEAK_VOWELS.get(vowel, VOWELS[vowel]) if stress == "0" else VOWELS[vowel])
    if prefer_e:
        opts["e"] = 0
    if prefer_o:
        opts["o"] = 0
    return sorted(opts.items(), key=lambda x: (x[1], x[0]))

def syllable(cons, vowel, stress="", prefer_e=False, prefer_o=False):
    for base, cost in vowel_options(vowel, stress, prefer_e=prefer_e, prefer_o=prefer_o):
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
        if cons=="W" and base=="i":
            yield "い",cost+1

def pronunciations(phonemes, word=""):
    parsed = [split_phone(p) for p in phonemes]
    # Expand rhotic schwa followed by a vowel: camera -> ka-me-ra, memory -> me-mo-ri.
    expanded = []
    for i, (p, st) in enumerate(parsed):
        if p == "ER" and i + 1 < len(parsed) and parsed[i + 1][0] in VOWELS:
            expanded.append(("ER_V", st or "0"))
            expanded.append(("R", ""))
        else:
            expanded.append((p, st))

    n = len(expanded)
    has_e_suffix = bool(word) and word.endswith(E_SUFFIXES)
    has_or_suffix = bool(word) and word.endswith("or")
    has_re_prefix = bool(word) and word.startswith("re")
    has_o_not_a = bool(word) and ("o" in word[:4]) and ("a" not in word[:4])

    def is_vowel(tok):
        return tok in VOWELS or tok == "ER_V"

    def syl(cons, tok, st, pos_end):
        if tok == "ER_V":
            o_cost = 0 if ("or" in word or "our" in word) else 1
            e_cost = 0 if ("er" in word or "ar" in word or o_cost == 1) else 1
            for base, cost in (("e", e_cost), ("o", o_cost)):
                if cons in ROWS:
                    yield ROWS[cons][base], cost
            return
        near_end = pos_end >= n - 2
        prefer_e = (
            (st == "0" and has_e_suffix and near_end and tok in ("AH", "IH"))
            or (st == "0" and has_re_prefix and pos_end <= 2 and tok in ("IY", "AH", "IH"))
        )
        prefer_o = (tok == "AA" and pos_end <= 3 and has_o_not_a)
        yield from syllable(cons, tok, st, prefer_e=prefer_e, prefer_o=prefer_o)
        # Word-final -or (cursor, tensor, vector) can read as -oru in Japanese.
        if has_or_suffix and pos_end == n and tok == "ER" and cons in ROWS:
            yield ROWS[cons]["o"] + "る", 0

    best={0:{"":0}}
    def add(pos, prefix, cost):
        bucket=best.setdefault(pos,{})
        if cost<bucket.get(prefix,999):
            bucket[prefix]=cost

    for i in range(n):
        variants=sorted(best.get(i,{}).items(), key=lambda x:(x[1],x[0]))[:MAX_VARIANTS]
        if not variants:
            continue
        p, st = expanded[i]
        nextp, nextst = expanded[i+1] if i+1<n else ("", "")
        next2, next2st = expanded[i+2] if i+2<n else ("", "")
        options=[]
        if is_vowel(p):
            options.extend((i+1,k,c) for k,c in syl("", p, st, i+1))
        elif p in CODA:
            if p in PALATAL and nextp=="Y" and is_vowel(next2):
                options.extend((i+3,k,c) for k,c in syl(p+"+Y", next2, next2st, i+3))
            if is_vowel(nextp):
                options.extend((i+2,k,c) for k,c in syl(p, nextp, nextst, i+2))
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
                if p=="R" and i>0 and is_vowel(expanded[i-1][0]):
                    options.append((i+1,"",0))
                    if expanded[i-1][0] in ("EH","IH","IY"):
                        options.append((i+1,"あ",1))
        for prefix,cost in variants:
            for pos,k,c in options:
                add(pos,prefix+k,cost+c)
    return sorted(best.get(n,{}).items(),key=lambda x:(x[1],x[0]))[:MAX_VARIANTS]

def build(src, dst):
    pairs=defaultdict(dict)
    words=set()
    for line in Path(src).open(encoding="utf-8"):
        line=line.split("#",1)[0].strip()
        if not line: continue
        word,*phones=line.split()
        word=re.sub(r"\(\d+\)$","",word)
        if not re.fullmatch("[a-z]{3,24}",word): continue
        for reading,cost in pronunciations(phones, word):
            key=fold(reading)
            if not 3<=len(key)<=24: continue
            if cost>3: continue
            old=pairs[key].get(word,999)
            if cost<old: pairs[key][word]=cost
            words.add(word)
    count=0
    with Path(dst).open("w",encoding="utf-8",newline="\n") as out:
        for key, matches in sorted(pairs.items()):
            for word,cost in sorted(matches.items(),key=lambda x:(x[1],len(x[0]),x[0]))[:MAX_ROWS_PER_READING]:
                print(key,word,cost,sep="\t",file=out)
                count+=1
    print(f"Pronunciation index: {len(words)} English spellings, {len(pairs)} readings, {count} rows")
    return len(words),count

if __name__=="__main__":
    build(sys.argv[1],sys.argv[2])
