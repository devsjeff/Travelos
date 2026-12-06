// Shared building blocks that give every screen the website's look.
package com.travelos.india.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.travelos.india.core.formatDay
import com.travelos.india.core.parseDay
import com.travelos.india.core.prettyDay
import com.travelos.india.core.today
import com.travelos.india.data.photoModel
import com.travelos.india.ui.theme.Tos

/* ---------- layout ---------- */

/** A scrolling page. [title] adds a header; [onBack] adds the website's square back button. */
@Composable
fun Screen(title: String? = null, onBack: (() -> Unit)? = null, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        if (title != null) Header(title, onBack, subtitle)
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Spacer(Modifier.height(2.dp))
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun Header(title: String, onBack: (() -> Unit)? = null, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Tos.c.panel)
                        .border(1.dp, Tos.c.line, RoundedCornerShape(12.dp)).clickable(onClickLabel = "Back", onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) { Text("←", style = MaterialTheme.typography.titleLarge, color = Tos.c.text) }
                Spacer(Modifier.width(12.dp))
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = Tos.c.text)
        }
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Tos.c.muted, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun TosCard(modifier: Modifier = Modifier, highlight: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(Tos.c.panel)
            .border(1.dp, if (highlight) Tos.c.accent else Tos.c.line, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Tos.c.text, modifier = Modifier.weight(1f))
        if (action != null) Text(
            action, style = MaterialTheme.typography.labelLarge, color = Tos.c.accent,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(6.dp),
        )
    }
}

@Composable
fun Note(text: String, color: Color = Tos.c.muted) = Text(text, style = MaterialTheme.typography.bodySmall, color = color)

@Composable
fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = Tos.c.text)

@Composable
fun EmptyState(emoji: String, text: String, button: String? = null, onClick: () -> Unit = {}) {
    TosCard {
        Text(emoji, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tos.c.muted, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        if (button != null) PrimaryButton(button, onClick = onClick)
    }
}

/* ---------- buttons, chips, tags ---------- */

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), enabled: Boolean = true, brush: Brush? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.alpha(if (enabled) 1f else 0.45f).clip(shape).background(brush ?: Tos.c.gradient)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Tos.c.onAccent, textAlign = TextAlign.Center) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, color: Color = Tos.c.accent, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.clip(shape).background(Tos.c.panel2).border(BorderStroke(1.dp, color), shape).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Tos.c.text, textAlign = TextAlign.Center) }
}

@Composable
fun Chip(text: String, selected: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.clip(shape).background(if (selected) Tos.c.accent2.copy(alpha = 0.18f) else Tos.c.panel2)
            .border(1.dp, if (selected) Tos.c.accent2 else Tos.c.line, shape).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Tos.c.text) }
}

@Composable
fun <T> ChipRow(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option -> Chip(label(option), option == selected) { onSelect(option) } }
    }
}

@Composable
fun Tag(text: String, color: Color = Tos.c.accent) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = color,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f)).padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

/* ---------- inputs ---------- */

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth(),
    keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true, password: Boolean = false, placeholder: String = "",
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = modifier, label = { Text(label) }, singleLine = singleLine,
        minLines = if (singleLine) 1 else 3, shape = RoundedCornerShape(14.dp),
        placeholder = if (placeholder.isBlank()) null else ({ Text(placeholder, color = Tos.c.muted) }),
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Tos.c.panel2, unfocusedContainerColor = Tos.c.panel2, focusedBorderColor = Tos.c.accent,
            unfocusedBorderColor = Tos.c.line, focusedTextColor = Tos.c.text, unfocusedTextColor = Tos.c.text,
        ),
    )
}

@Composable
fun Stepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = Tos.c.text, modifier = Modifier.weight(1f))
        GhostButton("−") { if (value > min) onChange(value - 1) }
        Text("$value", style = MaterialTheme.typography.titleMedium, color = Tos.c.text, modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
        GhostButton("+") { if (value < max) onChange(value + 1) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: String, minDay: String = today(), onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TosCard(onClick = { open = true }) {
        Note(label)
        Text("📅  " + if (value.isBlank()) "Choose date" else prettyDay(value), style = MaterialTheme.typography.titleSmall, color = Tos.c.text)
    }
    if (open) {
        val min = parseDay(minDay) ?: 0L
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = parseDay(value) ?: min,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= min
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { picker.selectedDateMillis?.let { onChange(formatDay(it)) }; open = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirm, color = Tos.c.red) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep") } },
    )
}

/* ---------- photos ---------- */

@Composable
fun Photo(ref: String, modifier: Modifier = Modifier.fillMaxWidth(), height: Dp? = 160.dp, radius: Dp = 16.dp) {
    AsyncImage(
        model = photoModel(ref), contentDescription = null, contentScale = ContentScale.Crop,
        modifier = modifier.then(if (height != null) Modifier.height(height) else Modifier).clip(RoundedCornerShape(radius)).background(Tos.c.panel2),
    )
}

@Composable
fun Avatar(name: String, size: Dp = 56.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Tos.c.gradient), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase().ifBlank { "?" }, style = MaterialTheme.typography.headlineSmall, color = Tos.c.onAccent)
    }
}

/* ---------- outside apps ---------- */

private fun Context.launch(intent: Intent, missing: String) {
    runCatching { startActivity(intent) }.onFailure { Toast.makeText(this, missing, Toast.LENGTH_LONG).show() }
}

fun Context.openWeb(url: String) = launch(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "No app can open this link")

fun Context.dial(number: String) = launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))), "This device cannot make calls")

fun Context.whatsApp(number: String, message: String) {
    val digits = number.filter { it.isDigit() }.let { if (it.length == 10) "91$it" else it }
    openWeb("https://wa.me/$digits?text=" + Uri.encode(message))
}

fun Context.sms(number: String, message: String) =
    launch(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))).putExtra("sms_body", message), "No SMS app found")

fun Context.openMap(query: String) =
    launch(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query))), "No map app found")
