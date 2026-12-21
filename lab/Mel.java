// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

public final class Mel {
    private static native int judge(long a,long b,long c);
    private static volatile int status;
    public static int state(){return status;}
    public static synchronized void start(){
        if(status!=0)return;
        status=1;
        new Thread(()->{
            try {
                System.loadLibrary("MeltypeNative");
                status=classify("google")>=0?2:-1;
            }catch(LinkageError|RuntimeException e){status=-1;}
        },"Meltype-warmup").start();
    }
    public static boolean english(String raw){
        if(status!=2||raw.length()<3||raw.length()>24)return false;
        try {return classify(raw)==1;}
        catch(LinkageError|RuntimeException e){status=-1;return false;}
    }
    private static int classify(String word){
        long[] packed=new long[3];
        for(int i=0;i<word.length();i++){
            char c=word.charAt(i);
            if(c<'a'||c>'z')return 0;
            packed[i/8]|=((long)c)<<(8*(i%8));
        }
        return judge(packed[0],packed[1],packed[2]);
    }
}
