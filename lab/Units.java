// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;
import java.util.regex.*;

/** Exact readings only; candidates, never an automatic rewrite of Japanese text. */
public final class Units {
    private static final Map<String,String> VALUES=new LinkedHashMap<>();
    private static final Pattern NUMBER=Pattern.compile("^([+-]?[0-9]+(?:\\.[0-9]+)?(?:-[0-9]+(?:\\.[0-9]+)?)?)[ \\u3000]*(.+)$");
    static {
        for(String row:new String[]{
            "mm みり みりめーとる","cm せんち せんちめーとる","m めーとる",
            "km きろめーとる","μm まいくろめーとる","nm なのめーとる",
            "g ぐらむ","kg きろぐらむ","mg みりぐらむ",
            "ms みりびょう みりせかんど","s びょう せかんど",
            "Hz へるつ","kHz きろへるつ","MHz めがへるつ","GHz ぎがへるつ",
            "fps えふぴーえす ふれーむぱーせかんど",
            "KB きろばいと","MB めがばいと","GB ぎがばいと","TB てらばいと",
            "kbps きろびっとぱーせかんど","Mbps めがびっとぱーせかんど",
            "Gbps ぎがびっとぱーせかんど","MB/s めがばいとぱーせかんど",
            "W わっと","kW きろわっと","V ぼると","A あんぺあ","mAh みりあんぺああわー",
            "px ぴくせる","MP めがぴくせる","% ぱーせんと","℃ せっし"
        }){
            String[] fields=row.split(" ");
            for(int i=1;i<fields.length;i++)VALUES.put(fields[i],fields[0]);
        }
    }
    public static String candidate(String input){
        String text=Words.normalize(input);
        String unit=VALUES.get(text);
        if(unit!=null)return unit;
        Matcher m=NUMBER.matcher(text);
        if(!m.matches())return null;
        unit=VALUES.get(m.group(2));
        return unit==null?null:m.group(1)+unit;
    }
}
