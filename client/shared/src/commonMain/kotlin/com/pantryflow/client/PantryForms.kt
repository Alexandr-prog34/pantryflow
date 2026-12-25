package com.pantryflow.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
internal fun PantryForm(state: PantryState, form: Form) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var reference by rememberSaveable { mutableStateOf(if (form == Form.SERVER) state.backend else "") }
    var category by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableStateOf(if (form == Form.PRODUCT) "0" else "") }
    var unit by rememberSaveable { mutableStateOf(Measure.PIECE) }
    var storage by rememberSaveable { mutableStateOf(Storage.FRIDGE) }
    var bought by rememberSaveable { mutableStateOf("") }
    var expires by rememberSaveable { mutableStateOf("") }
    var productId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var listRefreshRequested by rememberSaveable { mutableStateOf(false) }

    val enabled = !state.busy
    val listContent = when (form) {
        Form.CREATE_HOME, Form.JOIN_HOME -> state.homes
        Form.PRODUCT -> state.products
        Form.BATCH, Form.ADJUST -> state.batches
        Form.SHOPPING, Form.PURCHASE -> state.items
        else -> null
    }
    val hasName = form in listOf(Form.PROFILE, Form.CREATE_HOME, Form.PRODUCT)
    val takesDates = form == Form.BATCH || form == Form.PURCHASE
    val takesQuantity = form in listOf(Form.PRODUCT, Form.BATCH, Form.ADJUST, Form.SHOPPING)
    val selectedProduct = state.catalog.find { it.id == productId }
    val purchaseItem = (state.items as? Content.Data)?.value?.find { it.id == state.targetItem?.id }
    val purchaseAlreadySubmitted = form == Form.PURCHASE &&
        purchaseItem?.status in listOf(ShoppingStatus.PENDING, ShoppingStatus.PURCHASED)
    val normalQuantity = Validation.quantity(quantity, allowZero = form == Form.PRODUCT, signed = form == Form.ADJUST)
    val normalAddress = Validation.server(reference)
    val purchaseDate = Validation.date(bought)
    val expirationDate = Validation.date(expires)
    val nameError = when {
        !hasName -> null
        form == Form.PRODUCT && name.trim().length !in 1..120 -> "Введите название от 1 до 120 символов."
        form != Form.PRODUCT && name.trim().length !in 2..100 -> "Введите от 2 до 100 символов."
        else -> null
    }
    val emailError = "Введите email в формате name@example.com".takeIf { form == Form.PROFILE && !Validation.email(email) }
    val referenceError = when {
        form == Form.EXISTING_PROFILE && !Validation.profileId(reference) -> "Вставьте UUID из карточки профиля."
        form == Form.JOIN_HOME && !Regex("[A-Za-z0-9]{12}").matches(reference.trim()) -> "Введите код из 12 букв и цифр."
        form == Form.SERVER && normalAddress == null -> "Введите адрес вроде http://127.0.0.1:8080 без пути."
        else -> null
    }
    val categoryError = "Категория должна быть до 80 символов.".takeIf { form == Form.PRODUCT && category.trim().length > 80 }
    val quantityError = when {
        !takesQuantity || normalQuantity != null -> null
        form == Form.ADJUST -> "Введите ненулевое изменение, например −2 вводится как -2."
        form == Form.PRODUCT -> "Введите число от 0, максимум три знака после запятой."
        else -> "Введите число больше 0, максимум три знака после запятой."
    }
    val boughtError = "Введите существующую дату в формате ГГГГ-ММ-ДД."
        .takeIf { takesDates && bought.isNotBlank() && purchaseDate == null }
    val expiresError = when {
        !takesDates -> null
        expires.isNotBlank() && expirationDate == null -> "Введите существующую дату в формате ГГГГ-ММ-ДД."
        purchaseDate != null && expirationDate != null && expirationDate < purchaseDate -> "Срок годности раньше даты покупки."
        else -> null
    }
    val valid = listOf(nameError, emailError, referenceError, categoryError, quantityError, boughtError, expiresError).all { it == null } &&
        (form != Form.SHOPPING || selectedProduct != null)
    val details = BatchDetails(storage, purchaseDate?.toString(), expirationDate?.toString())

    Dialog(onDismissRequest = state::closeForm) {
        Surface(shape = MaterialTheme.shapes.extraLarge, tonalElevation = 2.dp) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(form.heading(), style = MaterialTheme.typography.headlineSmall)
                Column(
                    Modifier.weight(1f, fill = false).heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (hasName) {
                        Field(if (form == Form.PROFILE) "Имя" else "Название", name, { name = it }, enabled,
                            nameError.takeIf { attempted || name.isNotEmpty() })
                    }
                    when (form) {
                        Form.PROFILE -> Field("Email", email, { email = it }, enabled, emailError.takeIf { attempted || email.isNotEmpty() })
                        Form.EXISTING_PROFILE, Form.JOIN_HOME, Form.SERVER -> {
                            val label = when (form) {
                                Form.EXISTING_PROFILE -> "ID профиля"
                                Form.JOIN_HOME -> "Код приглашения"
                                else -> "Адрес backend"
                            }
                            Field(label, reference, { reference = it }, enabled, referenceError.takeIf { attempted || reference.isNotEmpty() })
                            if (form == Form.SERVER) Text("Для эмулятора Android используйте http://10.0.2.2:8080.")
                        }
                        Form.PRODUCT -> {
                            Field("Категория (необязательно)", category, { category = it }, enabled, categoryError)
                            Choices("Единица измерения", Measure.entries, unit, { it.label }, enabled) { unit = it }
                        }
                        Form.SHOPPING -> {
                            OutlinedButton(onClick = { menuOpen = true }, enabled = enabled) {
                                Text(selectedProduct?.name ?: "Выбрать продукт")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                state.catalog.forEach { product ->
                                    DropdownMenuItem(text = { Text(product.name) }, onClick = {
                                        productId = product.id
                                        menuOpen = false
                                    })
                                }
                            }
                            if (attempted && selectedProduct == null) Banner("Выберите продукт.", error = true)
                        }
                        else -> Unit
                    }
                    if (takesQuantity) {
                        val label = when (form) {
                            Form.PRODUCT -> "Минимальный остаток"
                            Form.ADJUST -> "Изменение количества"
                            else -> "Количество"
                        }
                        Field(label, quantity, { quantity = it }, enabled, quantityError.takeIf { attempted || quantity.isNotEmpty() })
                        if (form == Form.ADJUST) {
                            Text("Текущий остаток: ${displayQuantity(state.targetBatch?.quantity.orEmpty())}. Отрицательное число уменьшает остаток.")
                        }
                    }
                    if (takesDates) {
                        Choices("Место хранения", Storage.entries, storage, { it.label }, enabled) { storage = it }
                        Field("Дата покупки (необязательно)", bought, { bought = it }, enabled, boughtError,
                            placeholder = "ГГГГ-ММ-ДД")
                        Field("Срок годности (необязательно)", expires, { expires = it }, enabled, expiresError,
                            placeholder = "ГГГГ-ММ-ДД")
                    }
                    state.formError?.let { Banner(it, error = true) }
                    if (state.uncertainWrite && listContent != null) {
                        OutlinedButton(
                            onClick = {
                                listRefreshRequested = true
                                state.reload()
                            },
                            enabled = enabled && (!listRefreshRequested || listContent != Content.Loading),
                        ) {
                            Text("Проверить список")
                        }
                        if (purchaseAlreadySubmitted) {
                            Banner("Сервер уже принял покупку. Закройте форму и проверьте её статус.")
                        } else if (listRefreshRequested) {
                            when (listContent) {
                                Content.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                                is Content.Error -> Banner(listContent.message, error = true)
                                is Content.Data -> Text("Список обновлён. Закройте форму, чтобы посмотреть результат.")
                            }
                        }
                    }
                }
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = state::closeForm, enabled = enabled) { Text("Отмена") }
                    Button(onClick = {
                        attempted = true
                        listRefreshRequested = false
                        if (valid) when (form) {
                            Form.PROFILE -> state.createProfile(email.trim(), name.trim())
                            Form.EXISTING_PROFILE -> state.openProfile(reference.trim())
                            Form.CREATE_HOME -> state.createHome(name.trim())
                            Form.JOIN_HOME -> state.joinHome(reference.trim())
                            Form.PRODUCT -> state.createProduct(NewProduct(name.trim(), unit, category.trim().ifEmpty { null }, checkNotNull(normalQuantity)))
                            Form.BATCH -> state.addBatch(checkNotNull(normalQuantity), details)
                            Form.ADJUST -> state.adjustBatch(checkNotNull(normalQuantity))
                            Form.SHOPPING -> state.addItem(checkNotNull(selectedProduct), checkNotNull(normalQuantity))
                            Form.PURCHASE -> state.purchase(details)
                            Form.SERVER -> state.saveBackend(checkNotNull(normalAddress))
                        }
                    }, enabled = enabled && !purchaseAlreadySubmitted) {
                        Text(if (state.busy) "Отправляем…" else form.action())
                    }
                }
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    change: (String) -> Unit,
    enabled: Boolean,
    error: String?,
    placeholder: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = change,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
    )
}

@Composable
private fun <T> Choices(
    title: String,
    values: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: Boolean,
    change: (T) -> Unit,
) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEach { value ->
            FilterChip(selected = selected == value, onClick = { change(value) }, enabled = enabled, label = {
                Text(label(value))
            })
        }
    }
}

private fun Form.heading(): String = when (this) {
    Form.PROFILE -> "Новый профиль"
    Form.EXISTING_PROFILE -> "Существующий профиль"
    Form.CREATE_HOME -> "Новый дом"
    Form.JOIN_HOME -> "Приглашение в дом"
    Form.PRODUCT -> "Новый продукт"
    Form.BATCH -> "Новая партия"
    Form.ADJUST -> "Остаток партии"
    Form.SHOPPING -> "Позиция покупки"
    Form.PURCHASE -> "Провести покупку"
    Form.SERVER -> "Подключение к серверу"
}

private fun Form.action(): String = when (this) {
    Form.PROFILE, Form.CREATE_HOME -> "Создать"
    Form.EXISTING_PROFILE -> "Открыть"
    Form.JOIN_HOME -> "Вступить"
    Form.PRODUCT, Form.BATCH, Form.SHOPPING -> "Добавить"
    Form.ADJUST, Form.SERVER -> "Сохранить"
    Form.PURCHASE -> "Куплено"
}
