// SPDX-License-Identifier: GPL-3.0-or-later
using Meltype.Detection;
var source = Directory.EnumerateFiles(args[0], "*.txt", SearchOption.AllDirectories)
    .Where(p => Path.GetFileName(p).Contains("english",StringComparison.OrdinalIgnoreCase)
             || Path.GetFileName(p).Contains("proper",StringComparison.OrdinalIgnoreCase));
var tokens = source.SelectMany(p=>File.ReadLines(p))
    .Where(line=>!line.StartsWith('#'))
    .Select(line=>line.Trim().Split(new char[]{' ', '\t'})[0].ToLowerInvariant())
    .Where(w=>w.Length is >=3 and <=24 && w.All(char.IsAsciiLetter))
    .Distinct(StringComparer.Ordinal)
    .Where(SumireJudge.English).OrderBy(w=>w,StringComparer.Ordinal).ToArray();
Console.WriteLine($"WordJudge selected {tokens.Length} English words");
if(tokens.Length<100) throw new Exception("Missing dictionary");
File.WriteAllLines(args[1],tokens);
