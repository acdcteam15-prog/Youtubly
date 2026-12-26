package com.youtubly.app.presentation.look

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.youtubly.app.look.AccentEntry
import com.youtubly.app.look.ActiveLook
import com.youtubly.app.look.Appearance
import com.youtubly.app.look.Corners
import com.youtubly.app.look.L
import com.youtubly.app.look.LookPrefs
import com.youtubly.app.look.LookResolver
import com.youtubly.app.look.Pattern
import com.youtubly.app.look.SavedLook
import com.youtubly.app.look.ThemeCatalog
import com.youtubly.app.look.Themes
import com.youtubly.app.look.prayer.PrayerCities
import com.youtubly.app.presentation.components.PlainBackground
import com.youtubly.app.presentation.components.SimpleTopBar
import com.youtubly.app.presentation.components.miniBarClearance
import com.youtubly.app.presentation.theme.AccentFill
import com.youtubly.app.presentation.theme.ArabicTypography
import com.youtubly.app.presentation.theme.CoverShape
import com.youtubly.app.presentation.theme.PillShape
import com.youtubly.app.presentation.theme.Tokens
import com.youtubly.app.presentation.theme.YoutublyTypography
import com.youtubly.app.presentation.theme.cardFill
import com.youtubly.app.presentation.theme.headerButtonColors
import com.youtubly.app.presentation.theme.heroFill
import com.youtubly.app.presentation.theme.switchColors

/** Settings > Appearance: the one place where the look of the whole app is chosen. In English or Arabic (right to left). */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs by Themes.prefs(ctx).collectAsStateWithLifecycle()
    val ar = L.isAr(prefs.language)
    CompositionLocalProvider(LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        MaterialTheme(colorScheme = MaterialTheme.colorScheme, shapes = MaterialTheme.shapes, typography = if (ar) ArabicTypography else YoutublyTypography) {
            AppearanceContent(prefs, Words(ar), onBack) { change -> Themes.update(ctx, change) }
        }
    }
}

/** Picks the English or the Arabic text. */
internal class Words(val ar: Boolean) {
    operator fun invoke(en: String, arabic: String) = if (ar) arabic else en
}

private typealias Change = ((LookPrefs) -> LookPrefs) -> Unit

@Composable
private fun AppearanceContent(p: LookPrefs, t: Words, onBack: () -> Unit, change: Change) {
    val shown = Tokens.look
    val look = shown.look
    var part by rememberSaveable { mutableIntStateOf(0) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var cityOpen by rememberSaveable { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }

    PlainBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            SimpleTopBar(t("Appearance", "المظهر"), onBack) {
                TextButton(onClick = { change { LookResolver.surprise(it, System.currentTimeMillis()) } }, colors = headerButtonColors()) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t("Surprise me", "فاجئني"))
                }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp + miniBarClearance()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "today") { TodayCard(p, look, t) }
                item(key = "parts") {
                    Segments(listOf(t("Theme", "السمة"), t("Accent", "اللون"), t("Style", "الشكل"), t("Saved", "المحفوظة")), part, Modifier.padding(top = 8.dp)) { part = it }
                }
                when (part) {
                    0 -> themePart(p, look, shown.night, t, choosing, { choosing = it }, { cityOpen = true }, change)
                    1 -> accentPart(p, look, shown.night, t, change)
                    2 -> stylePart(p, look, shown.night, t, change)
                    else -> savedPart(p, shown.night, t, { naming = true }, change)
                }
            }
        }
    }
    if (cityOpen) CityDialog(p, t, { cityOpen = false }) { city -> cityOpen = false; change { it.copy(city = city) } }
    if (naming) NameDialog(L.title(look, t.ar), t, { naming = false }) { name ->
        naming = false
        change { it.copy(saved = (it.saved + SavedLook(name, look.theme, look.accent, look.pattern, look.corners, look.gradients, it.appearance)).takeLast(SavedLook.MAX)) }
    }
}

// ---------------- today ----------------

@Composable
private fun TodayCard(p: LookPrefs, look: ActiveLook, t: Words) {
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).heroFill().padding(20.dp)) {
        Text(if (p.daily) t("Today's look", "مظهر اليوم") else t("Your theme", "سمتك"), style = MaterialTheme.typography.bodyMedium, color = Tokens.c.kOnPrimarySoft)
        Text(L.title(look, t.ar), style = MaterialTheme.typography.headlineMedium, color = Tokens.c.kOnPrimary)
        if (p.daily) {
            val city = LookResolver.city(p).label(t.ar)
            val fajr = LookResolver.fajr(p, System.currentTimeMillis())
            Text(t("Changes at Fajr · $fajr in $city", "تتغيّر مع الفجر · $fajr في $city"), style = MaterialTheme.typography.bodySmall, color = Tokens.c.kOnPrimarySoft)
        }
    }
}

// ---------------- theme ----------------

private fun LazyListScope.themePart(
    p: LookPrefs, look: ActiveLook, night: Boolean, t: Words, choosing: Boolean, setChoosing: (Boolean) -> Unit, onCity: () -> Unit, change: Change
) {
    item(key = "mode") {
        Label(t("Mode", "الوضع"))
        val modes = listOf(Appearance.SYSTEM to t("System", "النظام"), Appearance.LIGHT to t("Light", "فاتح"), Appearance.DARK to t("Dark", "داكن"))
        Segments(modes.map { it.second }, modes.indexOfFirst { it.first == p.appearance }) { i -> change { it.copy(appearance = modes[i].first) } }
    }
    item(key = "daily") {
        Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(MaterialTheme.shapes.large).cardFill(Tokens.c.kCardBg).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Toggle(t("A new theme every day", "سمة جديدة كل يوم"), t("The same one as Booky, everywhere in the app", "نفس سمة بوكي، في كل أنحاء التطبيق"), p.daily) { on ->
                setChoosing(false); change { it.copy(daily = on) }
            }
            if (p.daily) {
                Toggle(t("Special days", "المناسبات"), t("Friday, Ramadan, the Eids and National Day", "الجمعة ورمضان والعيدان واليوم الوطني"), p.specialDays) { on -> change { it.copy(specialDays = on) } }
                Toggle(t("Morning note", "إشعار الصباح"), t("A silent notification at sunrise with the day's theme", "إشعار صامت عند الشروق بسمة اليوم"), p.morningNote) { on -> change { it.copy(morningNote = on) } }
                RowLine(t("City", "المدينة"), t("For Fajr and sunrise", "لوقت الفجر والشروق"), onCity) {
                    Text(LookResolver.city(p).label(t.ar), style = MaterialTheme.typography.labelLarge, color = Tokens.c.kAccentDark)
                }
                Words2(t("Hijri date", "التاريخ الهجري"), t("Move it if your country is a day ahead or behind", "عدّله إن سبق بلدك أو تأخّر يومًا"))
                Segments((-2..2).map { if (it > 0) "+$it" else "$it" }, p.hijriShift + 2, Modifier.padding(bottom = 8.dp)) { i -> change { it.copy(hijriShift = i - 2) } }
            }
        }
    }
    if (p.daily) item(key = "turns") {
        val count = LookResolver.pool(p).size
        OutlinedButton(onClick = { setChoosing(!choosing) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(if (choosing) t("Done", "تم") else t("Themes in turn: $count of ${ThemeCatalog.themes.size} · choose", "السمات المتناوبة: $count من ${ThemeCatalog.themes.size} · اختر"))
        }
        Note(
            if (choosing) t("Tap a theme to take it out of the turns or put it back. At least two stay in.", "المس سمة لإخراجها من التناوب أو إعادتها. تبقى اثنتان على الأقل.")
            else t("Tap a theme to keep it. The daily change then turns off.", "المس سمة لتثبيتها، فيتوقف التغيير اليومي.")
        )
    } else item(key = "all") { Label(t("Themes", "السمات")) }
    grid("theme", ThemeCatalog.themes, 3) { e ->
        val on = if (choosing) e.key !in p.excluded else e.key == look.theme
        Choice(e.label(t.ar), on, Modifier.weight(1f).alpha(if (choosing && !on) 0.45f else 1f), check = choosing, onClick = {
            change { if (choosing) LookResolver.toggle(it, e.key) else it.copy(daily = false, theme = e.key) }
        }) { ThemePreview(e.key, night, look.accent, look.pattern, p.corners, p.gradients, Modifier.fillMaxWidth().height(140.dp)) }
    }
}

// ---------------- accent ----------------

private fun LazyListScope.accentPart(p: LookPrefs, look: ActiveLook, night: Boolean, t: Words, change: Change) {
    item(key = "accent_note") {
        Note(t("The colour of buttons, marks and progress. It works with every theme.", "لون الأزرار والعلامات والتقدّم، ويناسب كل السمات."))
        if (look.occasion != null) Note(t("Today is a special day with an accent of its own. Your choice shows from the next day.", "اليوم مناسبة لها لونها الخاص، ويظهر اختيارك من الغد."))
    }
    grid("accent", listOf<AccentEntry?>(null) + ThemeCatalog.accents, 4) { a ->
        val key = a?.key.orEmpty()
        val c = remember(look.theme, night, key) { ThemeCatalog.colors(look.theme, night, key) }
        Choice(a?.label(t.ar) ?: t("Theme's own", "من السمة"), p.accent == key, Modifier.weight(1f), onClick = { change { it.copy(accent = key) } }) {
            Box(
                Modifier.padding(vertical = 8.dp).size(44.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(c.kAccent), Color(c.kAccentDark)))),
                contentAlignment = Alignment.Center
            ) { if (p.accent == key) Icon(Icons.Rounded.Check, null, tint = Color(c.kTextOnAccent)) }
        }
    }
}

// ---------------- style ----------------

private fun LazyListScope.stylePart(p: LookPrefs, look: ActiveLook, night: Boolean, t: Words, change: Change) {
    item(key = "corners") {
        Label(t("Corners of the cards", "زوايا البطاقات"))
        val all = listOf(Corners.SQUARE to t("Sharp", "حادة"), Corners.SOFT to t("Soft", "ناعمة"), Corners.ROUND to t("Round", "مستديرة"))
        Segments(all.map { it.second }, all.indexOfFirst { it.first == p.corners }) { i -> change { it.copy(corners = all[i].first) } }
    }
    item(key = "pages") {
        Label(t("Colour of the pages", "لون الصفحات"))
        Segments(listOf(t("Flat", "لون ثابت"), t("Gradient", "تدرّج")), if (p.gradients) 1 else 0) { i -> change { it.copy(gradients = i == 1) } }
    }
    item(key = "pattern") {
        Label(t("Pattern behind the pages", "زخرفة خلف الصفحات"))
        if (look.occasion?.pattern != null) Note(t("Today's special look has a pattern of its own.", "لمظهر اليوم زخرفته الخاصة."))
    }
    grid("pattern", Pattern.all, 4) { key ->
        val name = when (key) { Pattern.STARS -> t("Stars", "نجوم"); Pattern.LATTICE -> t("Lattice", "شبك"); Pattern.DOTS -> t("Dots", "نقاط"); else -> t("Plain", "سادة") }
        Choice(name, p.pattern == key, Modifier.weight(1f), onClick = { change { it.copy(pattern = key) } }) {
            ThemePreview(look.theme, night, look.accent, key, p.corners, p.gradients, Modifier.fillMaxWidth().height(112.dp))
        }
    }
    item(key = "more") {
        Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(MaterialTheme.shapes.large).cardFill(Tokens.c.kCardBg).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Toggle(
                t("App icon follows the theme", "أيقونة التطبيق تتبع السمة"),
                t("It changes a moment after you leave the app, when nothing is playing", "تتغيّر بعد مغادرة التطبيق بلحظات، حين لا يعمل أي مقطع"), p.iconFollows
            ) { on -> change { it.copy(iconFollows = on) } }
            Words2(t("Language of this page, the widgets and the morning note", "لغة هذه الصفحة والأدوات وإشعار الصباح"), "")
            val langs = listOf("system" to t("System", "النظام"), "en" to "English", "ar" to "العربية")
            Segments(langs.map { it.second }, langs.indexOfFirst { it.first == p.language }.coerceAtLeast(0), Modifier.padding(bottom = 8.dp)) { i -> change { it.copy(language = langs[i].first) } }
        }
    }
    item(key = "reset") {
        OutlinedButton(onClick = {
            change { it.copy(daily = false, theme = ThemeCatalog.DEFAULT, accent = "", pattern = Pattern.NONE, corners = Corners.SOFT, gradients = false) }
        }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(t("Back to the original look", "العودة إلى المظهر الأصلي")) }
    }
}

// ---------------- saved looks ----------------

private fun LazyListScope.savedPart(p: LookPrefs, night: Boolean, t: Words, onSave: () -> Unit, change: Change) {
    item(key = "save") {
        Note(t("Keep a theme, accent and style together and bring them back with one tap.", "احفظ السمة واللون والشكل معًا واستعدها بلمسة واحدة."))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth(), enabled = p.saved.size < SavedLook.MAX) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(if (p.saved.size < SavedLook.MAX) t("Save the look on screen", "احفظ المظهر الحالي") else t("Delete one first: ${SavedLook.MAX} is the most", "احذف واحدًا أولًا: الحد ${SavedLook.MAX}"))
        }
    }
    items(p.saved.withIndex().toList().asReversed(), key = { "look_${it.index}_${it.value.name}" }) { (index, s) ->
        val dark = when (s.appearance) { Appearance.DARK -> true; Appearance.LIGHT -> false; else -> night }
        val current = !p.daily && LookResolver.apply(p, s) == p
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).cardFill(Tokens.c.kCardBg)
                .clickable { change { LookResolver.apply(it, s) } }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemePreview(s.theme, dark, s.accent, s.pattern, s.corners, s.gradients, Modifier.width(60.dp).height(96.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, color = Tokens.c.kTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val accent = ThemeCatalog.accents.firstOrNull { it.key == s.accent }?.label(t.ar)
                Text(listOfNotNull(ThemeCatalog.theme(s.theme).label(t.ar), accent).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Tokens.c.kTextSecondary)
            }
            if (current) Icon(Icons.Rounded.Check, t("In use", "مستخدم"), tint = Tokens.c.kAccentDark)
            IconButton(onClick = { change { it.copy(saved = it.saved.filterIndexed { i, _ -> i != index }) } }) { Icon(Icons.Rounded.Delete, t("Delete ${s.name}", "حذف ${s.name}"), tint = Tokens.c.kTextSecondary) }
        }
    }
}

// ---------------- dialogs ----------------

@Composable
private fun CityDialog(p: LookPrefs, t: Words, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(query) { PrayerCities.search(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("City", "المدينة")) },
        text = {
            Column {
                OutlinedTextField(
                    query, { query = it }, singleLine = true, shape = PillShape, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(t("Search", "بحث")) }, leadingIcon = { Icon(Icons.Rounded.Search, null) }
                )
                LazyColumn(Modifier.height(320.dp).padding(top = 8.dp)) {
                    items(found, key = { it.en + it.lat }) { c ->
                        val on = c.en == p.city
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CoverShape).clickable { onPick(c.en) }.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c.label(t.ar), Modifier.weight(1f), color = if (on) Tokens.c.kAccentDark else Tokens.c.kTextPrimary, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                            if (on) Icon(Icons.Rounded.Check, null, tint = Tokens.c.kAccentDark)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("Close", "إغلاق")) } }
    )
}

@Composable
private fun NameDialog(suggested: String, t: Words, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(suggested) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Name of this look", "اسم هذا المظهر")) },
        text = { OutlinedTextField(name, { name = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onSave(name.trim()) }, enabled = name.isNotBlank()) { Text(t("Save", "حفظ")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Cancel", "إلغاء")) } }
    )
}

// ---------------- building blocks ----------------

@Composable
private fun Label(s: String) =
    Text(s, Modifier.padding(top = 16.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall, color = Tokens.c.kTextSecondary)

@Composable
private fun Note(s: String) =
    Text(s, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = Tokens.c.kTextSecondary)

/** A title with a line under it. */
@Composable
private fun Words2(title: String, hint: String) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Tokens.c.kTextPrimary)
        if (hint.isNotEmpty()) Text(hint, style = MaterialTheme.typography.bodySmall, color = Tokens.c.kTextSecondary)
    }
}

@Composable
private fun RowLine(title: String, hint: String, onClick: () -> Unit, end: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CoverShape).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Words2(title, hint) }
        Spacer(Modifier.width(12.dp))
        end()
    }
}

@Composable
private fun Toggle(title: String, hint: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CoverShape).toggleable(on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) { Words2(title, hint) }
        Spacer(Modifier.width(12.dp))
        Switch(on, onCheckedChange = null, colors = switchColors())
    }
}

/** One choice out of a few, side by side. */
@Composable
private fun Segments(names: List<String>, selected: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tokens.c.kSurfaceVariant).padding(4.dp)) {
        names.forEachIndexed { i, name ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                    .then(if (on) Modifier.background(AccentFill) else Modifier)
                    .selectable(on, role = Role.RadioButton) { if (!on) onPick(i) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) Tokens.c.kTextOnAccent else Tokens.c.kTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A picture with a name under it, framed in the accent when chosen. */
@Composable
private fun Choice(name: String, on: Boolean, modifier: Modifier, check: Boolean = false, onClick: () -> Unit, picture: @Composable () -> Unit) {
    val c = Tokens.c
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(if (on) c.kAccent.copy(alpha = 0.14f) else Color.Transparent)
            .border(if (on) 2.dp else 1.dp, if (on) c.kAccentDark else c.kDivider, RoundedCornerShape(14.dp))
            .selectable(on, role = Role.RadioButton, onClick = onClick).padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        picture()
        Text(
            (if (check && on) "✓ " else "") + name, Modifier.padding(vertical = 6.dp), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) c.kAccentDark else c.kTextPrimary
        )
    }
}

/** Rows of [columns] equal cells. */
private fun <T> LazyListScope.grid(id: String, all: List<T>, columns: Int, cell: @Composable RowScope.(T) -> Unit) {
    val rows = all.chunked(columns)
    items(rows.size, key = { "$id$it" }) { r ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rows[r].forEach { cell(it) }
            repeat(columns - rows[r].size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
