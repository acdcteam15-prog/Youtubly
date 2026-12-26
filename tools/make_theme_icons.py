"""Makes everything Android can only read from resource files, out of the colours in look/ThemeTable.kt:

  - a launcher icon for every theme, by day and by night, and its entry in AndroidManifest.xml
  - a splash screen for every theme

Run it from the project folder after a theme colour changes:  python tools/make_theme_icons.py
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = ROOT / "app/src/main"
RES = MAIN / "res"
LOOK = MAIN / "java/com/youtubly/app/look"
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by tools/make_theme_icons.py: do not edit -->\n'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'
PLAY = "M44,36 C44,33.8 46.4,32.5 48.3,33.6 L74,50.6 C75.7,51.7 75.7,54.3 74,55.4 L48.3,72.4 C46.4,73.5 44,72.2 44,70 Z"

source = (LOOK / "ThemeTable.kt").read_text(encoding="utf-8")
keys = re.findall(r'"(\w+)"', source.split("val KEYS")[1].split("const val LIGHT")[0])


def table(name):
    rows = source.split(f'const val {name} = """')[1].split('"""')[0].strip().splitlines()
    cells = [r.split() for r in rows]
    return {k: {r[0]: r[1 + i] for r in cells} for i, k in enumerate(keys)}


def luminance(c):
    v = [int(c[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    v = [x / 12.92 if x < 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in v]
    return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2]


def contrast(a, b):
    a, b = sorted((luminance(a), luminance(b)), reverse=True)
    return (a + 0.05) / (b + 0.05)


def mark(c, back):
    """The play sign: the theme's accent, or the next colour that shows well enough on [back]."""
    for k in ("kAccent", "kBrand", "kAccentDark", "kOnPrimary"):
        if contrast(c[k], back) >= 3:
            return c[k]
    return c["kTextPrimary"]


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(HEAD + text, encoding="utf-8", newline="\n")


def vector(color):
    return (f'<vector {NS}\n    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
            f'    <path android:fillColor="{color}" android:pathData="{PLAY}" />\n</vector>\n')


modes = {"": table("LIGHT"), "_night": table("DARK")}
aliases = []
for key in keys:
    for suffix, colors in modes.items():
        c = colors[key]
        name = f"ic_look_{key}{suffix}"
        write(RES / f"drawable/{name}_fg.xml", vector("#" + mark(c, c["kPrimary"])))
        write(RES / f"mipmap-anydpi/{name}.xml",
              f'<adaptive-icon {NS}>\n    <background android:drawable="@color/{name}_bg" />\n'
              f'    <foreground android:drawable="@drawable/{name}_fg" />\n    <monochrome android:drawable="@drawable/ic_launcher_foreground" />\n</adaptive-icon>\n')
        aliases.append((f".icon.{key}" + (".night" if suffix else ""), f"@mipmap/{name}"))
    write(RES / f"drawable/splash_{key}.xml", vector(f"@color/splash_{key}_mark"))

write(RES / "values/look_icon_colors.xml", "<resources>\n" + "".join(
    f'    <color name="ic_look_{k}{s}_bg">#{c[k]["kPrimary"]}</color>\n' for k in keys for s, c in modes.items()) + "</resources>\n")
for folder, colors in (("values", modes[""]), ("values-night", modes["_night"])):
    write(RES / folder / "look_splash_colors.xml", "<resources>\n" + "".join(
        f'    <color name="splash_{k}">#{colors[k]["kBackground"]}</color>\n'
        f'    <color name="splash_{k}_mark">#{mark(colors[k], colors[k]["kBackground"])}</color>\n' for k in keys) + "</resources>\n")
write(RES / "values/look_splash.xml", "<resources>\n" + "".join(
    f'    <style name="Theme.Youtubly.Starting.{k.capitalize()}">\n'
    f'        <item name="windowSplashScreenBackground">@color/splash_{k}</item>\n'
    f'        <item name="windowSplashScreenAnimatedIcon">@drawable/splash_{k}</item>\n    </style>\n' for k in keys) + "</resources>\n")

(LOOK / "SplashLook.kt").write_text('''package com.youtubly.app.look

import android.app.Activity
import android.os.Build
import com.youtubly.app.R

/** The splash screen of the next start, in the active theme (Android 12+). Made by tools/make_theme_icons.py: do not edit. */
object SplashLook {
    fun apply(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching { activity.splashScreen.setSplashScreenTheme(style(Themes.active(activity).theme)) }
    }

    private fun style(theme: String): Int = when (theme) {
''' + "".join(f'        "{k}" -> R.style.Theme_Youtubly_Starting_{k.capitalize()}\n' for k in keys[1:]) +
    f"        else -> R.style.Theme_Youtubly_Starting_{keys[0].capitalize()}\n    }}\n}}\n", encoding="utf-8", newline="\n")

BEGIN, END = "        <!-- theme icons: begin (tools/make_theme_icons.py) -->\n", "        <!-- theme icons: end -->\n"
block = "".join(f'''        <activity-alias android:name="{n}" android:targetActivity=".AppActivity" android:enabled="false" android:exported="true"
            android:icon="{i}" android:roundIcon="{i}" android:label="@string/app_name">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
            <meta-data android:name="android.app.shortcuts" android:resource="@xml/shortcuts" />
        </activity-alias>
''' for n, i in aliases)
manifest = MAIN / "AndroidManifest.xml"
text = manifest.read_text(encoding="utf-8")
before, rest = text.split(BEGIN)
manifest.write_text(before + BEGIN + block + END + rest.split(END)[1], encoding="utf-8", newline="\n")
print(f"{len(aliases)} icons, {len(keys)} splash screens")
