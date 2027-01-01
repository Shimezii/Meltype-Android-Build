// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;
import java.util.function.Predicate;

/** Derived profiles: no new preference storage and no implicit changes on opening settings. */
public final class SettingsGroup {
    private SettingsGroup(){}
    public static final List<String> ENGLISH=List.of("mel","dict","exactTechnical","englishPredict");
    public static final List<String> CORRECTION=List.of("typo","qwertyContextCorrection","englishTypos");
    public static final int OFF=0, STANDARD=1, CUSTOM=2;
    public static int state(List<String> keys,Predicate<String> enabled){
        long n=keys.stream().filter(enabled).count();
        return n==0?OFF:n==keys.size()?STANDARD:CUSTOM;
    }
    /** Only explicit Standard/Off selections return updates. */
    public static Map<String,Boolean> updates(List<String> keys,int selection){
        if(selection!=OFF&&selection!=STANDARD)return Collections.emptyMap();
        Map<String,Boolean> result=new LinkedHashMap<>();
        for(String key:keys)result.put(key,selection==STANDARD);
        return result;
    }
    public static int coreMode(boolean enabled,boolean realtime){
        return !enabled?0:realtime?2:1;
    }
    public static Map<String,Boolean> coreUpdates(int mode){
        if(mode==0)return Map.of("core",false); // Retain latent realtime preference.
        if(mode==1||mode==2)return Map.of("core",true,"realtime",mode==2);
        return Collections.emptyMap();
    }
}
