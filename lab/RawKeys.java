// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** Current composition only. Used in read-only editors without learning, logs or inference. */
public final class RawKeys {
    private String shown="",raw="";
    public void clear(){shown="";raw="";}
    public String forInput(String input){return shown.equals(input)?raw:"";}
    public static boolean isTraceChar(Character tap){
        if(tap==null)return false;
        char c=tap;
        return (c>='a'&&c<='z')||(c>='A'&&c<='Z')||(c>='0'&&c<='9')||"._-@/+:#".indexOf(c)>=0;
    }
    public void record(String before,String after,Character tap,boolean delete){
        if(after.isEmpty() || after.length()>48 || after.equals(before) || delete ||
            !isTraceChar(tap) || (!before.isEmpty() && (!before.equals(shown)||raw.isEmpty()||raw.length()>=48))){
            clear();return;
        }
        raw=(before.isEmpty()?"":raw)+tap;
        shown=after;
    }
}
