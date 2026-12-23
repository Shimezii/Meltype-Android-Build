set -eu
case "$1" in
  x86_64) rid=linux-bionic-x64; triple=x86_64 ;;
  arm64-v8a) rid=linux-bionic-arm64; triple=aarch64 ;;
  *) exit 2 ;;
esac
cat > core/Judge.csproj <<'EOF'
<Project Sdk="Microsoft.NET.Sdk">
<PropertyGroup>
<OutputType>Exe</OutputType>
<TargetFramework>net11.0</TargetFramework>
<ImplicitUsings>enable</ImplicitUsings>
<AssemblyName>Meltype.Core.DevTools</AssemblyName>
<InvariantGlobalization>true</InvariantGlobalization>
</PropertyGroup>
<ItemGroup><ProjectReference Include="../mel/src/Meltype.Core/Meltype.Core.csproj" /></ItemGroup>
</Project>
EOF
export PATH="$ANDROID_HOME/ndk/29.0.14206865/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
export CC=$triple-linux-android26-clang CXX=$triple-linux-android26-clang++
dotnet publish core/Judge.csproj -c Release -r "$rid" -p:PublishAot=true -p:DisableUnsupportedError=true -p:PublishAotUsingRuntimePack=true -p:AndroidApiLevelMin=26 -o "$RUNNER_TEMP/core"
out=sumire/app/src/main/jniLibs/$1
mkdir -p "$out"
cp "$RUNNER_TEMP/core/Meltype.Core.DevTools" "$out/liblabcore.so"
llvm-readelf -l "$out/liblabcore.so" | grep interpreter
