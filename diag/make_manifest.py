import re, sys
aar, out, pkg = sys.argv[1], sys.argv[2], sys.argv[3]
s = open(aar, encoding='utf-8').read()
s = s.replace('package="org.mozilla.geckoview"', 'package="%s"' % pkg)
s = s.replace('<uses-sdk android:minSdkVersion="26" />',
              '<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="33" />')
s = s.replace('<manifest ', '<manifest android:versionCode="1" android:versionName="diag" ', 1)
acts = (
    ' android:label="Golden Fox diag" android:debuggable="true">\n'
    '        <activity android:name="%s.DiagActivity" android:exported="true">\n'
    '            <intent-filter><action android:name="android.intent.action.MAIN"/>'
    '<category android:name="android.intent.category.LAUNCHER"/></intent-filter>\n'
    '        </activity>\n'
    '        <activity android:name="%s.GeckoActivity" android:exported="false" android:process=":gecko" />\n'
) % (pkg, pkg)
s = re.sub(r'<application(\s[^>]*)?>', lambda m: '<application' + (m.group(1) or '') + acts, s, count=1)
open(out, 'w', encoding='utf-8').write(s)
print('manifest written for', pkg)
