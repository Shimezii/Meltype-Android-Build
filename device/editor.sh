set -eu
sdk="$ANDROID_HOME/platforms/android-35/android.jar"
if [[ ! -e "$sdk" ]]; then sdkmanager 'platforms;android-35'; fi
bt=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
mkdir -p classes dex
cat > AndroidManifest.xml <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="lab.editor">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
<application android:theme="@android:style/Theme.Material.Light.NoActionBar"><activity android:name=".Typing" android:exported="true"/></application></manifest>
XML
cat > Typing.java <<'JAVA'
package lab.editor;
public class Typing extends android.app.Activity {
  public void onCreate(android.os.Bundle b){
    super.onCreate(b);
    android.widget.EditText field=new android.widget.EditText(this);
    field.setHint("Test");
    field.setInputType(getIntent().getIntExtra("inputType",1));
    if(getIntent().hasExtra("imeOptions") || getIntent().getBooleanExtra("private",false)){
      field.setImeOptions(getIntent().getIntExtra("imeOptions",field.getImeOptions())
          | (getIntent().getBooleanExtra("private",false) ? android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING : 0));
    }
    setContentView(field,new android.view.ViewGroup.LayoutParams(-1,480));
  }
}
JAVA
javac -source 8 -target 8 -cp "$sdk" -d classes Typing.java
"$bt/d8" --lib "$sdk" --output dex classes/lab/editor/Typing.class
"$bt/aapt" package -f -M AndroidManifest.xml -I "$sdk" -F raw.apk
(cd dex; zip -q ../raw.apk classes.dex)
"$bt/zipalign" 4 raw.apk editor.apk
keytool -genkeypair -alias test -keystore temp.jks -storepass ephemeral -keyalg RSA -dname CN=Emulator
"$bt/apksigner" sign --ks temp.jks --ks-pass pass:ephemeral editor.apk

