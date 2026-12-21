// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

public final class Mel {
    private static native int judge(long a,long b,long c);
    static { System.loadLibrary("sumirejudge"); }
    static int classify(String word){

        long[] packed=new long[3];
        for(int i=0;i<word.length();i++){
            char c=word.charAt(i);
            if(c<'a'||c>'z')return 0;
            packed[i/8]|=((long)c)<<(8*(i%8));
        }
        return judge(packed[0],packed[1],packed[2]);
    }
}
