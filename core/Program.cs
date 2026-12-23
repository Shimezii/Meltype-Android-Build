// SPDX-License-Identifier: GPL-3.0-or-later
using Meltype.Detection;
using System.Text;
Console.OutputEncoding = new UTF8Encoding(false);
var detector = CompositionDetector.CreateDefault();
var learning = new LanguageLearning();
Console.WriteLine("ready");
while (Console.ReadLine() is string raw) {
    if (raw.Length is < 3 or > 48 || !raw.All(char.IsAsciiLetterLower)) break;
    try {
        var parsed = detector.Romaji.AnalyzeFragment(raw);
        var units = parsed.Tokens.Select(t => new CompositionUnit(t.Kana,t.Romaji)).ToArray();
        if (string.Concat(units.Select(u=>u.Raw)) + parsed.Partial != raw)
            units = raw.Select(c=>new CompositionUnit(c.ToString(),c.ToString())).ToArray();
        var pending = units.Sum(u=>u.Raw.Length)==raw.Length ? "" : parsed.Partial;
        var parts = detector.Segment(learning, units, pending, null, null, false, false, false, true, true);
        var ok = string.Concat(parts.Select(p=>p.Raw))==raw && parts.Any(p=>p.IsEnglish);
        Console.WriteLine(ok ? string.Concat(parts.Select(p=>p.IsEnglish?p.Raw:p.Kana)) : "-");
    } catch { Console.WriteLine("-"); }
}
