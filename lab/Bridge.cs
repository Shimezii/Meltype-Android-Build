// SPDX-License-Identifier: GPL-3.0-or-later
using System.Runtime.InteropServices;
namespace Meltype.CApi;
public static class SumireBridge {
    // Packed ASCII avoids pinning Java objects or retaining Android references.
    [UnmanagedCallersOnly(EntryPoint="Java_lab_sumire_Mel_judge")]
    public static int Judge(nint env, nint clazz, long a, long b, long c) {
        try {
            Span<char> letters = stackalloc char[24];
            int count = 0;
            foreach (long block in new[]{a,b,c}) {
                for(int i=0;i<8;i++) {
                    char ch = (char)((block >> (8*i)) & 255);
                    if(ch == 0) break;
                    if(!char.IsAsciiLetter(ch)) return 0;
                    letters[count++]=ch;
                }
            }
            return count>=3 && Meltype.Detection.SumireJudge.English(new string(letters[..count])) ? 1 : 0;
        } catch { return -1; }
    }
}
