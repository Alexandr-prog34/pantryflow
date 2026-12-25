package com.pantryflow.client

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val colors = lightColorScheme(
    primary = Color(0xFF2C624F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEDE2),
    onPrimaryContainer = Color(0xFF193D30),
    secondary = Color(0xFF51654E),
    secondaryContainer = Color(0xFFE7EEDF),
    tertiary = Color(0xFF795C14),
    tertiaryContainer = Color(0xFFF9EBC1),
    onTertiaryContainer = Color(0xFF4F3A03),
    background = Color(0xFFF5F5EF),
    surface = Color(0xFFFFFEF8),
    onSurface = Color(0xFF202C25),
    onSurfaceVariant = Color(0xFF48584D),
    outline = Color(0xFF78877C),
    outlineVariant = Color(0xFFD7DED2),
    error = Color(0xFFA9362E),
    errorContainer = Color(0xFFFFE5E0),
    onErrorContainer = Color(0xFF641E18),
)

@Composable
fun PantryApp(state: PantryState) {
    MaterialTheme(colorScheme = colors) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                PantryHeader(state)
                key(state.profile?.id, state.home?.id, state.tab, state.product?.id) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            Modifier.widthIn(max = 920.dp).fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            state.notice?.let { Banner(it) }
                            state.pageError?.let { Banner(it, error = true) }
                            if (state.busy || state.checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                            when {
                                state.profile == null -> Welcome(state)
                                state.home == null -> HomesScreen(state)
                                state.product != null -> BatchScreen(state, checkNotNull(state.product))
                                else -> Overview(state, checkNotNull(state.home))
                            }
                        }
                    }
                }
            }
        }
        state.form?.let { form -> key(form) { PantryForm(state, form) } }
        state.deletion?.let {
            AlertDialog(
                onDismissRequest = { state.confirmDelete(null) },
                title = { Text("Удалить позицию?") },
                text = { Text("Она исчезнет из общего списка покупок этого дома.") },
                confirmButton = {
                    Button(onClick = state::delete, enabled = !state.busy) {
                        Text(if (state.busy) "Удаляем…" else "Удалить")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { state.confirmDelete(null) }, enabled = !state.busy) { Text("Отмена") }
                },
            )
        }
    }
}

@Composable
private fun PantryHeader(state: PantryState) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FlowRow(
                Modifier.widthIn(max = 920.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "PantryFlow",
                    modifier = Modifier.align(Alignment.CenterVertically),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                if (state.home != null) {
                    TextButton(onClick = { state.back() }, enabled = !state.busy) {
                        Text(if (state.product == null) "Все дома" else "К запасам")
                    }
                }
                TextButton(onClick = { state.show(Form.SERVER) }, enabled = !state.busy && !state.restoring) {
                    Text("Сервер")
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun Welcome(state: PantryState) {
    Lead("Общие запасы и покупки", "Создайте профиль, чтобы завести дом или присоединиться по приглашению.")
    Panel {
        if (state.restoring) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Открываем профиль…")
        } else {
            Button(onClick = { state.show(Form.PROFILE) }) { Text("Создать профиль") }
            OutlinedButton(onClick = { state.show(Form.EXISTING_PROFILE) }) { Text("Открыть профиль по ID") }
            if (state.pageError != null && state.canRestore) {
                TextButton(onClick = state::restore) { Text("Повторить подключение") }
            }
        }
    }
}

@Composable
private fun HomesScreen(state: PantryState) {
    val profile = checkNotNull(state.profile)
    Lead("Мои дома", "Профиль: ${profile.displayName}")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { state.show(Form.CREATE_HOME) }, enabled = !state.busy) { Text("Создать дом") }
        OutlinedButton(onClick = { state.show(Form.JOIN_HOME) }, enabled = !state.busy) { Text("Вступить по коду") }
        TextButton(onClick = state::reload, enabled = !state.busy) { Text("Обновить") }
    }
    when (val homes = state.homes) {
        Content.Loading -> Loading("Загружаем дома…")
        is Content.Error -> LoadError(homes.message, state::reload)
        is Content.Data -> {
            if (homes.value.isEmpty()) Empty("Домов пока нет", "Создайте первый дом или введите код приглашения.")
            homes.value.forEach { home ->
                Panel {
                    Text(home.name, style = MaterialTheme.typography.titleLarge)
                    Invite(home)
                    Button(onClick = { state.selectHome(home) }, enabled = !state.busy) { Text("Открыть дом") }
                }
            }
        }
    }
    Panel {
        Text("ID профиля", style = MaterialTheme.typography.titleMedium)
        SelectionContainer { Text(profile.id, style = MaterialTheme.typography.bodyMedium) }
        TextButton(onClick = state::clearProfile, enabled = !state.busy) { Text("Сменить профиль") }
    }
}

@Composable
private fun Overview(state: PantryState, home: Home) {
    Lead(home.name, "Домашние продукты и общий список")
    Invite(home)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeTab.entries.forEach { tab ->
            FilterChip(selected = state.tab == tab, onClick = { state.selectTab(tab) }, enabled = !state.busy, label = {
                Text(tab.label)
            })
        }
        TextButton(onClick = state::reload, enabled = !state.busy) { Text("Обновить") }
    }
    if (state.tab == HomeTab.STOCK) StockScreen(state) else ShoppingScreen(state)
}

@Composable
private fun StockScreen(state: PantryState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = { state.show(Form.PRODUCT) }, enabled = !state.busy) { Text("Добавить продукт") }
        FilterChip(selected = state.lowOnly, onClick = state::toggleLow, enabled = !state.busy, label = {
            Text("Ниже минимума")
        })
    }
    when (val listing = state.products) {
        Content.Loading -> Loading("Загружаем продукты…")
        is Content.Error -> LoadError(listing.message, state::reload)
        is Content.Data -> {
            if (listing.value.isEmpty()) {
                if (state.lowOnly) Empty("Низких остатков нет", "У всех продуктов запас не ниже минимума.")
                else Empty("Запасов пока нет", "Добавьте продукт и укажите, сколько его есть.")
            }
            listing.value.forEach { product ->
                Panel {
                    Text(product.name, style = MaterialTheme.typography.titleLarge)
                    product.category?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text("В запасе ${displayQuantity(product.currentQuantity)} ${product.unit.label}", style = MaterialTheme.typography.titleMedium)
                    Text("Минимум ${displayQuantity(product.minimumQuantity)} ${product.unit.label}")
                    OutlinedButton(onClick = { state.selectProduct(product) }, enabled = !state.busy) {
                        Text("Посмотреть партии")
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchScreen(state: PantryState, product: Product) {
    Lead(product.name, "Количество, место хранения и сроки годности по партиям")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { state.show(Form.BATCH) }, enabled = !state.busy) { Text("Добавить партию") }
        TextButton(onClick = state::reload, enabled = !state.busy) { Text("Обновить") }
    }
    when (val listing = state.batches) {
        Content.Loading -> Loading("Загружаем партии…")
        is Content.Error -> LoadError(listing.message, state::reload)
        is Content.Data -> {
            if (listing.value.isEmpty()) Empty("Партий пока нет", "Добавьте партию вручную или отметьте покупку в списке.")
            listing.value.forEach { batch ->
                Panel {
                    Text("${displayQuantity(batch.quantity)} ${product.unit.label}", style = MaterialTheme.typography.titleLarge)
                    Text(batch.storage.label)
                    batch.purchasedOn?.let { Text("Куплено $it") }
                    batch.expiresOn?.let { Text("Годен до $it") }
                    OutlinedButton(onClick = { state.adjust(batch) }, enabled = !state.busy) { Text("Изменить остаток") }
                }
            }
        }
    }
}

@Composable
private fun ShoppingScreen(state: PantryState) {
    val loaded = state.items is Content.Data
    Button(onClick = { state.show(Form.SHOPPING) }, enabled = loaded && state.catalog.isNotEmpty() && !state.busy) {
        Text("Добавить в список")
    }
    if (state.catalogLoading && state.catalog.isEmpty()) Text("Загружаем каталог продуктов…")
    if (state.catalogError != null) Banner("Каталог продуктов временно недоступен. Обновите список позже.", error = true)
    when (val listing = state.items) {
        Content.Loading -> Loading("Загружаем список…")
        is Content.Error -> LoadError(listing.message, state::reload)
        is Content.Data -> {
            if (listing.value.isEmpty()) {
                if (state.catalogLoading || state.catalogError != null) {
                    Empty("Список пуст", "Каталог нужен, чтобы добавить продукт в список покупок.")
                } else if (state.catalog.isEmpty()) {
                    Empty("Список пуст", "Сначала добавьте продукт во вкладке «Запасы».")
                } else Empty("Список пуст", "Добавьте продукт, который нужно купить.")
            }
            listing.value.sortedBy { item -> item.status == ShoppingStatus.PURCHASED }.forEach { item ->
                val product = state.catalog.find { it.id == item.productId }
                Panel {
                    Text(product?.name ?: "Продукт", style = MaterialTheme.typography.titleLarge)
                    Text("${displayQuantity(item.quantity)} ${product?.unit?.label.orEmpty()}")
                    Banner(item.status.label, error = item.status == ShoppingStatus.FAILED)
                    if (item.status == ShoppingStatus.FAILED) {
                        Text(
                            if (item.failure == "PRODUCT_NOT_FOUND") "Продукт больше не найден в запасах."
                            else "Сервер отклонил данные партии.",
                        )
                    }
                    if (item.status in listOf(ShoppingStatus.OPEN, ShoppingStatus.FAILED)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { state.buy(item) }, enabled = !state.busy) {
                                Text(if (item.status == ShoppingStatus.FAILED) "Новая попытка" else "Отметить купленным")
                            }
                            TextButton(onClick = { state.confirmDelete(item) }, enabled = !state.busy) { Text("Удалить") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Invite(home: Home) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Код приглашения:", color = color)
        SelectionContainer { Text(home.inviteCode, color = color) }
    }
}

@Composable
private fun Lead(title: String, description: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun Banner(message: String, error: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (error) colors.errorContainer else colors.secondaryContainer,
        contentColor = if (error) colors.onErrorContainer else colors.onSecondaryContainer,
    ) {
        Text(message, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Loading(message: String) {
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.widthIn(max = 24.dp))
            Text(message)
        }
    }
}

@Composable
private fun Empty(title: String, hint: String) {
    Panel {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LoadError(message: String, retry: () -> Unit) {
    Panel {
        Banner(message, error = true)
        OutlinedButton(onClick = retry) { Text("Повторить загрузку") }
    }
}

internal fun displayQuantity(value: String): String =
    if ('.' in value) value.trimEnd('0').trimEnd('.').replace('.', ',') else value
