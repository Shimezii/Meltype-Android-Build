#!/usr/bin/env bash
set -euo pipefail
cp lab/Mel.cs mel/src/Meltype.Core/
mkdir -p generator
cp lab/Export.cs generator/Program.cs
cat > generator/Export.csproj <<'EOF'
<Project Sdk="Microsoft.NET.Sdk">
  <PropertyGroup>
    <OutputType>Exe</OutputType>
    <TargetFramework>net11.0</TargetFramework>
    <ImplicitUsings>enable</ImplicitUsings>
  </PropertyGroup>
  <ItemGroup>
    <ProjectReference Include="../mel/src/Meltype.Core/Meltype.Core.csproj" />
  </ItemGroup>
</Project>
EOF
dest="$PWD/sumire/app/src/main/assets/lab"
mkdir -p "$dest"
dotnet run -c Release --project generator/Export.csproj -- "$PWD/mel/dictionaries" "$dest/english.txt"
cp mel/LICENSE "$dest/GPL-3.txt"
cp mel/android/THIRD-PARTY-NOTICES.md "$dest/Meltype-notices.md"
cp sumire/LICENSE "$dest/Sumire-license.txt"
