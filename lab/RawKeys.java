// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** Current composition only. Used in read-only editors without learning, logs or inference. */
public final class RawKeys {
    private String shown="",raw="";
    public void clear(){shown="";raw="";}
    public String forInput(String input){return shown.equals(input)?raw:"";}
    public void record(String before,String after,Character tap,boolean delete){
        String key=tap==null?"":Words.normalize(tap.toString());
        if(after.isEmpty() || after.length()>48 || after.equals(before) || delete ||
            !key.matches("[a-z]") || (!before.isEmpty() && (!before.equals(shown)||raw.isEmpty()||raw.length()>=48))){
            clear();return;
        }
        raw=(before.isEmpty()?"":raw)+key;
        shown=after;
    }
}
