package com.contactqr

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.ContactsContract.Intents.Insert
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

class MainActivity : ComponentActivity() {

    /** Κάρτα που ήρθε από σύνδεσμο (π.χ. από μήνυμα) και περιμένει επιβεβαίωση. */
    private val incoming = mutableStateOf<ContactCard?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Μόνο στο πρώτο άνοιγμα: σε rotation (savedInstanceState != null) ή σε άνοιγμα από τα
        // πρόσφατα, το σύστημα ξαναδίνει το ίδιο intent και η κάρτα θα εμφανιζόταν ξανά.
        val fromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (savedInstanceState == null && !fromHistory) consumeIntent(intent)
        // Αν ο διάλογος ήταν ανοιχτός πριν από rotation, τον επαναφέρουμε.
        savedInstanceState?.getString(KEY_INCOMING)?.let { incoming.value = CardCodec.fromJson(it) }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            ContactQrTheme {
                ContactQrApp(incoming)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        incoming.value?.let { outState.putString(KEY_INCOMING, CardCodec.toJson(it)) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    /** Άνοιγμα από σύνδεσμο κάρτας: διαβάζουμε την κάρτα από το URL. */
    private fun consumeIntent(intent: Intent?) {
        if (intent == null) return
        val url = intent.data?.toString() ?: return
        CardCodec.fromUrl(url)?.let { incoming.value = it }
        // Η κάρτα διαβάστηκε: αφαιρούμε το URL ώστε να μην ξαναδιαβαστεί από το ίδιο intent.
        intent.data = null
    }

    private companion object {
        const val KEY_INCOMING = "incoming_card"
    }
}

// ---------------------------------------------------------------- UI

private val PHONE_TYPES = listOf("CELL" to "Κινητό", "WORK" to "Εργασία", "HOME" to "Σπίτι")
private val EMAIL_TYPES = listOf("WORK" to "Εργασία", "HOME" to "Προσωπικό")
private const val MAX_ENTRIES = 3
private const val URL_WARN_LENGTH = 1800

/** Καρτέλες: 0 = Κοινοποίηση (ο κώδικας QR), 1 = Κάρτα (η φόρμα), 2 = Οδηγίες. */
private const val TAB_SHARE = 0
private const val TAB_EDIT = 1
private const val TAB_HELP = 2

@Composable
fun ContactQrApp(incoming: MutableState<ContactCard?>) {
    val context = LocalContext.current
    val store = remember { CardStore(context) }
    // Πρώτη φορά (κενή κάρτα): ξεκινά από τη φόρμα. Αλλιώς από την «Κοινοποίηση».
    var tab by rememberSaveable { mutableIntStateOf(if (store.load().isEmpty) TAB_EDIT else TAB_SHARE) }

    Scaffold(
        containerColor = Palette.Haze,
        topBar = { AppHeader() },
        bottomBar = { BottomTabs(tab, onSelect = { tab = it }) },
    ) { padding ->
        // Ήπιο crossfade ανάμεσα στις καρτέλες.
        Crossfade(targetState = tab, modifier = Modifier.padding(padding).fillMaxSize(), label = "tab") { current ->
            when (current) {
                TAB_SHARE -> ShareScreen(store, onEdit = { tab = TAB_EDIT })
                TAB_EDIT -> CardEditorScreen(store)
                else -> InstructionsScreen()
            }
        }
    }

    incoming.value?.let { card ->
        ReceivedDialog(card = card, onDismiss = { incoming.value = null })
    }
}

/** Λογότυπο και όνομα της εφαρμογής, πάνω από όλες τις οθόνες. */
@Composable
fun AppHeader() {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppLogo(size = 36.dp)
        Column {
            Text("Contact QR", style = MaterialTheme.typography.titleLarge)
            Text(
                "Η επαφή σου με ένα σκανάρισμα",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Mute,
            )
        }
    }
}

/** Κάτω μπάρα καρτελών, με λεπτή γραμμή από πάνω για διαχωρισμό από το περιεχόμενο. */
@Composable
private fun BottomTabs(tab: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        LineIcon.Qr to "Κοινοποίηση",
        LineIcon.Card to "Κάρτα",
        LineIcon.Help to "Οδηγίες",
    )
    Column {
        HorizontalDivider(color = Palette.Line)
        NavigationBar(containerColor = Palette.Paper, tonalElevation = 0.dp) {
            items.forEachIndexed { index, (icon, label) ->
                NavigationBarItem(
                    selected = tab == index,
                    onClick = { onSelect(index) },
                    icon = { LineIconView(icon) },
                    label = { Text(label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Palette.Blue,
                        selectedTextColor = Palette.Ink,
                        indicatorColor = Palette.BlueSoft,
                        unselectedIconColor = Palette.Mute,
                        unselectedTextColor = Palette.Mute,
                    ),
                )
            }
        }
    }
}

/** Κοινό «σκελετό» για τις οθόνες με κύλιση. */
@Composable
private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

// ---------------------------------------------------------------- Κοινοποίηση

/**
 * Φτιάχνει την εικόνα QR του συνδέσμου. Επιστρέφει null αν ο σύνδεσμος είναι
 * τόσο μεγάλος που δεν χωράει σε QR κώδικα.
 */
fun qrImage(text: String, sizePx: Int): ImageBitmap? = try {
    val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, // ανοχή σε μικρές φθορές
        EncodeHintType.MARGIN to 1,                                // λευκό περιθώριο γύρω από τον κώδικα
    )
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    // Μαύρα τετράγωνα πάνω σε λευκό: οι κάμερες διαβάζουν καλύτερα αυτόν τον συνδυασμό.
    val pixels = IntArray(sizePx * sizePx) { i ->
        if (matrix.get(i % sizePx, i / sizePx)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888).asImageBitmap()
} catch (e: WriterException) {
    null
}

/** Η κοινοποίηση: μόνο ο κώδικας QR της κάρτας. Είναι πάντα ενεργή, δεν έχει διακόπτη. */
@Composable
fun ShareScreen(store: CardStore, onEdit: () -> Unit) {
    val card = remember { store.load() }
    val url = remember(card) { CardCodec.toUrl(card) }
    // Η εικόνα φτιάχνεται μία φορά για κάθε αλλαγή της κάρτας, όχι σε κάθε ανανέωση της οθόνης.
    val qr = remember(url) { if (card.isEmpty) null else qrImage(url, QR_PIXELS) }

    val status = when {
        card.isEmpty -> SendStatus("Κενή κάρτα", "Συμπλήρωσε πρώτα τα στοιχεία που θέλεις να μεταφέρεις.", Palette.Amber)
        qr == null -> SendStatus("Η κάρτα είναι πολύ μεγάλη", "Μείωσε τις σημειώσεις ή τα πεδία.", Palette.Red)
        else -> SendStatus(
            "Έτοιμο για σάρωση",
            "Ο άλλος ανοίγει την κάμερα του τηλεφώνου του και σκανάρει τον κώδικα.",
            Palette.Green,
            ready = true,
        )
    }

    ScreenColumn {
        SectionCard {
            // Ο κώδικας μένει σε λευκό φόντο: έτσι διαβάζεται σε κάθε φωτισμό και με σκούρο θέμα.
            if (status.ready && qr != null) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(MaterialTheme.shapes.medium)
                        .background(Color.White)
                        .padding(14.dp),
                ) {
                    Image(
                        bitmap = qr,
                        contentDescription = "Κώδικας QR με την κάρτα σου",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(QR_SHOWN),
                    )
                }
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(QR_SHOWN + 28.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(Palette.Raised),
                    contentAlignment = Alignment.Center,
                ) {
                    QrMark(markSize = 84.dp, color = Palette.Outline)
                }
            }
            StatusPill(status.label, status.color, Modifier.align(Alignment.CenterHorizontally))
            Text(
                status.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Mute,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (card.isEmpty) {
                PrimaryButton(text = "Συμπλήρωσε την κάρτα", onClick = onEdit)
            }
        }
    }
}

/** Η κατάσταση της οθόνης Κοινοποίηση: ετικέτα, λεπτομέρεια και αν ο κώδικας είναι έτοιμος. */
private data class SendStatus(val label: String, val detail: String, val color: Color, val ready: Boolean = false)

/** Μέγεθος της εικόνας που φτιάχνουμε (pixels) και όπως εμφανίζεται (dp). */
private const val QR_PIXELS = 720
private val QR_SHOWN = 260.dp

/** Κύριο κουμπί πλήρους πλάτους. */
@Composable
private fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    container: Color = Palette.Blue,
    content: Color = Palette.OnBlue,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

// ---------------------------------------------------------------- Οδηγίες

/** Οδηγίες χρήσης: πρώτη ρύθμιση, κοινοποίηση και λήψη. */
@Composable
fun InstructionsScreen() {
    ScreenColumn {
        Text("Οδηγίες", style = MaterialTheme.typography.headlineSmall)

        InstructionSection(
            "Πριν ξεκινήσεις",
            LineIcon.Card,
            listOf(
                "Πήγαινε στην καρτέλα «Κάρτα» και συμπλήρωσε τα στοιχεία που θέλεις να μεταφέρεις. Σώζονται αυτόματα.",
                "Στην ίδια καρτέλα βλέπεις και την προεπισκόπηση της κάρτας σου, όπως θα φαίνεται στον άλλον.",
                "Ό,τι αφήσεις κενό δεν μεταφέρεται.",
            ),
        )
        InstructionSection(
            "Πώς στέλνεις την κάρτα",
            LineIcon.Qr,
            listOf(
                "Άνοιξε την καρτέλα «Κοινοποίηση». Ο κώδικας QR της κάρτας σου είναι πάντα έτοιμος για σάρωση.",
                "Γύρισε το τηλέφωνό σου προς τον άλλον, με την οθόνη αναμμένη, ώστε να φαίνεται καθαρά ο κώδικας.",
                "Ο άλλος ανοίγει την κάμερα του τηλεφώνου του και σκανάρει τον κώδικα.",
                "Ανοίγει μια σελίδα στον browser του. Πατάει «Προσθήκη στις επαφές» και ανοίγει το αρχείο επαφής που κατεβαίνει.",
            ),
        )
        InstructionSection(
            "Πώς λαμβάνεις μια κάρτα",
            LineIcon.Phone,
            listOf(
                "Σκάναρε με την κάμερα τον κώδικα QR του άλλου.",
                "Στη σελίδα που ανοίγει, πάτα «Προσθήκη στις επαφές».",
                "Άνοιξε το αρχείο που κατέβηκε και διάλεξε την εφαρμογή Επαφές.",
            ),
        )
        Text(
            "Για να λάβεις κάρτα δεν χρειάζεσαι την εφαρμογή: αρκεί η κάμερα και ένας browser. " +
                "Για να στείλεις κάρτα χρειάζεται η εφαρμογή Contact QR σε Android.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Mute,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun InstructionSection(title: String, icon: LineIcon, steps: List<String>) {
    SectionCard(title = title, icon = icon) {
        steps.forEachIndexed { index, text ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                StepBadge(index + 1)
                Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Φόρμα κάρτας

/** Η φόρμα της κάρτας, σε ενότητες. Κάθε αλλαγή σώζεται αμέσως. */
@Composable
fun CardEditorScreen(store: CardStore) {
    var card by remember { mutableStateOf(store.load()) }

    fun update(new: ContactCard) {
        card = new
        store.save(new)
    }

    ScreenColumn {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Η κάρτα μου", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Τα στοιχεία αποθηκεύονται μόνο σε αυτό το τηλέφωνο και σώζονται αυτόματα. Ό,τι αφήσεις κενό δεν μεταφέρεται.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Mute,
            )
        }

        // Ζωντανή προεπισκόπηση της κάρτας όσο γράφεις.
        BusinessCard(card = card, onClick = null)

        SectionCard(title = "Όνομα", icon = LineIcon.Card) {
            Field("Όνομα", card.firstName) { update(card.copy(firstName = it)) }
            Field("Επώνυμο", card.lastName) { update(card.copy(lastName = it)) }
        }

        SectionCard(title = "Επικοινωνία", icon = LineIcon.Phone) {
            LabeledListEditor(
                title = "Τηλέφωνα",
                addLabel = "Προσθήκη τηλεφώνου",
                items = card.phones,
                types = PHONE_TYPES,
                defaultType = "CELL",
                keyboard = KeyboardType.Phone,
                onChange = { update(card.copy(phones = it)) },
            )
            HorizontalDivider(color = Palette.Line)
            LabeledListEditor(
                title = "Email",
                addLabel = "Προσθήκη email",
                items = card.emails,
                types = EMAIL_TYPES,
                defaultType = "WORK",
                keyboard = KeyboardType.Email,
                onChange = { update(card.copy(emails = it)) },
            )
        }

        SectionCard(title = "Εργασία", icon = LineIcon.Building) {
            Field("Εταιρεία", card.company) { update(card.copy(company = it)) }
            Field("Τίτλος / θέση", card.title) { update(card.copy(title = it)) }
        }

        SectionCard(title = "Website / social", icon = LineIcon.Globe) {
            LabeledListEditor(
                title = null,
                addLabel = "Προσθήκη συνδέσμου",
                items = card.websites,
                types = emptyList(),
                defaultType = "URL",
                keyboard = KeyboardType.Uri,
                onChange = { update(card.copy(websites = it)) },
            )
        }

        SectionCard(title = "Άλλα", icon = LineIcon.Note) {
            Field("Διεύθυνση", card.address, singleLine = false) { update(card.copy(address = it)) }
            Field("Σημειώσεις", card.notes, singleLine = false) { update(card.copy(notes = it)) }
        }

        SizeMeter(CardCodec.toUrl(card).length)
    }
}

/**
 * Μέγεθος του συνδέσμου σε σχέση με το όριο προειδοποίησης. Η μπάρα γίνεται
 * πορτοκαλί πάνω από 80% και κόκκινη όταν ξεπεραστεί το όριο.
 */
@Composable
private fun SizeMeter(urlLength: Int) {
    val ratio = (urlLength / URL_WARN_LENGTH.toFloat()).coerceIn(0f, 1f)
    val over = urlLength > URL_WARN_LENGTH
    val color = when {
        over -> Palette.Red
        ratio > 0.8f -> Palette.Amber
        else -> Palette.Blue
    }
    SectionCard(title = "Μέγεθος κάρτας") {
        Text(
            "$urlLength από $URL_WARN_LENGTH χαρακτήρες",
            style = MaterialTheme.typography.bodyMedium,
        )
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
            color = color,
            trackColor = Palette.Raised,
        )
        if (over) {
            Text(
                "Η κάρτα είναι μεγάλη και ο κώδικας QR μπορεί να γίνει δύσκολος στη σάρωση. Μείωσε τις σημειώσεις ή τα πεδία.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Κοινά χρώματα για όλα τα πεδία κειμένου: γεμάτο φόντο, μπλε περίγραμμα όταν έχει focus. */
@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Palette.Raised,
    unfocusedContainerColor = Palette.Raised,
    focusedBorderColor = Palette.Blue,
    unfocusedBorderColor = Palette.Line,
    focusedLabelColor = Palette.Blue,
    unfocusedLabelColor = Palette.Mute,
    cursorColor = Palette.Blue,
)

@Composable
private fun Field(
    label: String,
    value: String,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun LabeledListEditor(
    title: String?,
    addLabel: String,
    items: List<LabeledValue>,
    types: List<Pair<String, String>>,
    defaultType: String,
    keyboard: KeyboardType,
    onChange: (List<LabeledValue>) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)

        items.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (types.isNotEmpty()) {
                    TypePicker(types, item.type) { newType ->
                        onChange(items.toMutableList().also { it[index] = item.copy(type = newType) })
                    }
                }
                OutlinedTextField(
                    value = item.value,
                    onValueChange = { v ->
                        onChange(items.toMutableList().also { it[index] = item.copy(value = v) })
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors(),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    onChange(items.toMutableList().also { it.removeAt(index) })
                }) { LineIconView(LineIcon.Close, size = 20.dp, color = Palette.Mute) }
            }
        }

        if (items.size < MAX_ENTRIES) {
            TextButton(onClick = { onChange(items + LabeledValue(defaultType, "")) }) {
                LineIconView(LineIcon.Plus, size = 18.dp)
                Spacer(Modifier.width(8.dp))
                Text(addLabel)
            }
        }
    }
}

@Composable
private fun TypePicker(types: List<Pair<String, String>>, current: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, Palette.Line),
            contentPadding = PaddingValues(horizontal = 12.dp),
            // Σταθερό πλάτος: τα πεδία δίπλα ευθυγραμμίζονται, όποιος τύπος κι αν επιλεγεί.
            modifier = Modifier.height(56.dp).width(100.dp),
        ) {
            Text(
                types.firstOrNull { it.first == current }?.second ?: types.first().second,
                color = Palette.Ink,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            types.forEach { (key, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { onPick(key); open = false })
            }
        }
    }
}

// ---------------------------------------------------------------- Λήψη κάρτας (άνοιγμα συνδέσμου)

/** Μία γραμμή στοιχείου επαφής: εικονίδιο + κείμενο. */
@Composable
private fun ContactRow(icon: LineIcon, text: String, iconColor: Color = Palette.Mute, textColor: Color = Palette.Ink, maxLines: Int = Int.MAX_VALUE) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LineIconView(icon, size = 16.dp, color = iconColor)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Διάλογος για κάρτα που άνοιξε από σύνδεσμο: προεπισκόπηση και αποθήκευση στις επαφές. */
@Composable
fun ReceivedDialog(card: ContactCard, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val role = listOf(card.company, card.title).filter { it.isNotBlank() }.joinToString(" · ")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Paper,
        icon = { Avatar(card.firstName, card.lastName, size = 64.dp) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(card.displayName.ifBlank { "Νέα επαφή" }, textAlign = TextAlign.Center)
                if (role.isNotBlank()) {
                    Text(
                        role,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.Mute,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                card.phones.filter { it.value.isNotBlank() }.forEach { ContactRow(LineIcon.Phone, it.value) }
                card.emails.filter { it.value.isNotBlank() }.forEach { ContactRow(LineIcon.Mail, it.value) }
                card.websites.filter { it.value.isNotBlank() }.forEach { ContactRow(LineIcon.Globe, it.value) }
                if (card.address.isNotBlank()) ContactRow(LineIcon.Pin, card.address)
                if (card.notes.isNotBlank()) ContactRow(LineIcon.Note, card.notes)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    saveToContacts(context, card)
                    onDismiss()
                },
                shape = MaterialTheme.shapes.medium,
            ) { Text("Αποθήκευση στις επαφές") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Κλείσιμο") } },
    )
}

/**
 * Ανοίγει την οθόνη «Νέα επαφή» του τηλεφώνου με τα πεδία συμπληρωμένα.
 * Ο χρήστης επιβεβαιώνει με «Αποθήκευση»: δεν χρειάζεται άδεια εγγραφής στις επαφές.
 */
private fun saveToContacts(context: Context, card: ContactCard) {
    val intent = Intent(Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE

        putExtra(Insert.NAME, card.displayName)
        if (card.company.isNotBlank()) putExtra(Insert.COMPANY, card.company)
        if (card.title.isNotBlank()) putExtra(Insert.JOB_TITLE, card.title)
        if (card.address.isNotBlank()) putExtra(Insert.POSTAL, card.address)
        if (card.notes.isNotBlank()) putExtra(Insert.NOTES, card.notes)

        val phones = card.phones.filter { it.value.isNotBlank() }
        phones.getOrNull(0)?.let { putExtra(Insert.PHONE, it.value); putExtra(Insert.PHONE_TYPE, phoneType(it.type)) }
        phones.getOrNull(1)?.let { putExtra(Insert.SECONDARY_PHONE, it.value); putExtra(Insert.SECONDARY_PHONE_TYPE, phoneType(it.type)) }
        phones.getOrNull(2)?.let { putExtra(Insert.TERTIARY_PHONE, it.value); putExtra(Insert.TERTIARY_PHONE_TYPE, phoneType(it.type)) }

        val emails = card.emails.filter { it.value.isNotBlank() }
        emails.getOrNull(0)?.let { putExtra(Insert.EMAIL, it.value); putExtra(Insert.EMAIL_TYPE, emailType(it.type)) }
        emails.getOrNull(1)?.let { putExtra(Insert.SECONDARY_EMAIL, it.value); putExtra(Insert.SECONDARY_EMAIL_TYPE, emailType(it.type)) }
        emails.getOrNull(2)?.let { putExtra(Insert.TERTIARY_EMAIL, it.value); putExtra(Insert.TERTIARY_EMAIL_TYPE, emailType(it.type)) }

        val rows = ArrayList<ContentValues>()
        card.websites.filter { it.value.isNotBlank() }.forEach {
            rows += ContentValues().apply {
                put(ContactsContract.Data.MIMETYPE, Website.CONTENT_ITEM_TYPE)
                put(Website.URL, it.value)
            }
        }
        if (rows.isNotEmpty()) putParcelableArrayListExtra(Insert.DATA, rows)
    }

    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Δεν βρέθηκε εφαρμογή επαφών.", Toast.LENGTH_LONG).show()
    }
}

private fun phoneType(key: String) = when (key) {
    "WORK" -> Phone.TYPE_WORK
    "HOME" -> Phone.TYPE_HOME
    else -> Phone.TYPE_MOBILE
}

private fun emailType(key: String) = when (key) {
    "HOME" -> Email.TYPE_HOME
    else -> Email.TYPE_WORK
}

// ---------------------------------------------------------------- Κάρτα επαφής

/**
 * Η κάρτα σε μορφή πραγματικής business card (αναλογία 85,6 x 54 mm):
 * μονόγραμμα και όνομα πάνω, στοιχεία επικοινωνίας με εικονίδια κάτω,
 * αχνό σήμα QR στη γωνία και μια διακριτική «λάμψη» πάνω αριστερά.
 * onClick = null: μόνο προβολή (π.χ. προεπισκόπηση στη φόρμα).
 */
@Composable
fun BusinessCard(card: ContactCard, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(22.dp)
    // Τίτλος εργασίας και εταιρεία σε ξεχωριστές γραμμές: πρώτα ο τίτλος, από κάτω η εταιρεία.
    val jobTitle = card.title.trim()
    val company = card.company.trim()
    val contactLines = listOfNotNull(
        card.phones.firstOrNull { it.value.isNotBlank() }?.let { LineIcon.Phone to it.value },
        card.emails.firstOrNull { it.value.isNotBlank() }?.let { LineIcon.Mail to it.value },
        card.websites.firstOrNull { it.value.isNotBlank() }?.let { LineIcon.Globe to it.value },
        card.address.trim().takeIf { it.isNotEmpty() }
            ?.let { LineIcon.Pin to it.replace(Regex("\\s*\\n\\s*"), ", ") },
    )

    Box(
        Modifier
            .fillMaxWidth()
            // Πιο ψηλή κάρτα (πριν 1.586): χωράνε εταιρεία, τίτλος και διεύθυνση χωρίς περικοπή.
            .aspectRatio(1.3f)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Palette.CardTop, Palette.CardBottom)))
            // Λάμψη: ακτινική διαβάθμιση από την πάνω αριστερή γωνία προς διαφανές.
            .background(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset.Zero,
                    radius = 900f,
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        QrMark(
            markSize = 64.dp,
            color = Color.White.copy(alpha = 0.16f),
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(end = 64.dp),
            ) {
                Avatar(card.firstName, card.lastName, size = 44.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        card.displayName.ifBlank { "Χωρίς όνομα" },
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (jobTitle.isNotEmpty()) {
                        Text(
                            jobTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (company.isNotEmpty()) {
                        Text(
                            company,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                contactLines.forEach { (icon, line) ->
                    ContactRow(
                        icon = icon,
                        text = line,
                        iconColor = Color.White.copy(alpha = 0.6f),
                        textColor = Color.White,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}
