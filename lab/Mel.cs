// SPDX-License-Identifier: GPL-3.0-or-later
namespace Meltype.Detection;
public static class SumireJudge {
    private static readonly Lazy<CompositionDetector> Detector = new(() => CompositionDetector.CreateDefault());
    public static bool English(string word) =>
        Detector.Value.Words.IsDefinitelyEnglish(word) ||
        Detector.Value.Words.IsEnglishAtWordEnd(word, false);
}
