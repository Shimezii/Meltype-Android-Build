// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** EditorInfo policy, kept independent of Android so exact flag combinations can be regression tested. */
public final class EditorPolicy {
    public enum Mode { OFF, READ_ONLY, FULL }
    // Android InputType masks, class/variation constants and EditorInfo private-learning flag.
    private static final int CLASS_MASK=0xf, TEXT_CLASS=1, VARIATION_MASK=0xff0;
    private static final int NO_SUGGESTIONS=0x80000, NO_PERSONALIZED_LEARNING=0x1000000;
    private EditorPolicy(){}
    /** Optional inference-only access for ordinary text marked NO_SUGGESTIONS,
     * not private/no-personalized-learning, password, URL or email fields. */
    public static boolean contextOptInEligible(int type,int imeOptions) {
        if((type&CLASS_MASK)!=TEXT_CLASS || (imeOptions&NO_PERSONALIZED_LEARNING)!=0 ||
            (type&NO_SUGGESTIONS)==0)return false;
        int variant=type&VARIATION_MASK;
        return variant==0 || variant==0x40 || variant==0x50 || variant==0xa0;
    }
    public static Mode classify(int type,int imeOptions) {
        if((type & CLASS_MASK)!=TEXT_CLASS)return Mode.OFF;
        int variant=type & VARIATION_MASK;
        // normal, short message, long message, web edit text, email subject
        boolean ordinary=variant==0 || variant==0x40 || variant==0x50 || variant==0xa0 || variant==0x30;
        // URI, email address, web email address: explicit choices only, never learn or rewrite.
        if(!ordinary)return variant==0x10 || variant==0x20 || variant==0xd0 ? Mode.READ_ONLY : Mode.OFF;
        if((type & NO_SUGGESTIONS)!=0 || (imeOptions & NO_PERSONALIZED_LEARNING)!=0)
            return Mode.READ_ONLY;
        return Mode.FULL;
    }
}
