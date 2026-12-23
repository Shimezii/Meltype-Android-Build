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
        var units = new List<CompositionUnit>();
        var rest = raw;
        var pending = "";
        while (rest.Length > 0) {
            var parsed = detector.Romaji.AnalyzeFragment(rest);
            units.AddRange(parsed.Tokens.Select(t=>new CompositionUnit(t.Kana,t.Romaji)));
            if (parsed.IsValid) { pending = parsed.Partial; break; }
            var i = parsed.Tokens.Sum(t=>t.Romaji.Length);
            units.Add(new CompositionUnit(rest[i].ToString(), rest[i].ToString()));
            rest = rest[(i+1)..];
        }
        var parts = detector.Segment(learning, units, pending, null, null, false, false, false, true, true);
        var ok = string.Concat(parts.Select(p=>p.Raw))==raw && parts.Any(p=>p.IsEnglish);
        Console.WriteLine(ok ? string.Concat(parts.Select(p=>p.IsEnglish?p.Raw:p.Kana)) : "-");
    } catch { Console.WriteLine("-"); }
}
