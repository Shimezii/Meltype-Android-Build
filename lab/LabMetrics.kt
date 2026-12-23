// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

/** Runtime aggregate only: no input, app names, timestamps or event history. */
object LabMetrics {
    private var n=0L
    private var total=0L
    private var max=0L
    @Synchronized fun record(ns:Long){
        val value=ns.coerceIn(0L,10_000_000_000L)
        if(n>=100_000){n/=2;total/=2}
        n++;total+=value;max=maxOf(max,value)
    }
    @Synchronized fun summary():String {
        if(n==0L)return "Lab候補処理：未計測"
        return java.lang.String.format(java.util.Locale.JAPAN,"Lab候補処理：平均 %.2f ms / 最大 %.2f ms（%d回）",total.toDouble()/n/1e6,max/1e6,n)
    }
    @Synchronized fun clear(){n=0;total=0;max=0}
}
