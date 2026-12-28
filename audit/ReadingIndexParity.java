// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.nio.file.*;
import java.util.*;

/** Compare sampled real, generated dictionary queries with the immutable audit parent. */
public class ReadingIndexParity {
    private static void eq(Object expected,Object actual,String query){
        if(!expected.equals(actual))throw new AssertionError(query+": "+expected+" != "+actual);
    }
    public static void main(String[] args) throws Exception {
        Path path=Path.of(args[0]);
        List<String> rows=Files.readAllLines(path);
        LegacyReadingIndex old=new LegacyReadingIndex(rows);
        ReadingIndex packed;
        try(var input=Files.newInputStream(path)){packed=new ReadingIndex(input);}
        eq(old.size(),packed.size(),"row count");
        Set<String> queries=new LinkedHashSet<>();
        for(int i=0;i<rows.size();i+=97){
            String key=rows.get(i).split("\t",2)[0];
            queries.add(key);
            queries.add(key+"の");
            queries.add(key+"まで");
        }
        queries.addAll(List.of("Microsoft","", "パスワード!", "コンピューター","えまうんと","まいくろそふとの"));
        for(String q:queries){
            List<String> expected=old.suggest(q);
            eq(expected,packed.suggest(q),q+" all");
            eq(old.suggestExact(q),packed.suggestExact(q),q+" exact");
            eq(old.suggestWeak(q),packed.suggestWeak(q),q+" weak");
            eq(!expected.isEmpty(),packed.hasReading(q),q+" exists");
        }
        System.out.println("Parity PASS: "+rows.size()+" rows; "+queries.size()+" sampled queries; "+(queries.size()*4)+" comparisons");
    }
}
