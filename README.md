# PantryFlow

PantryFlow помогает вести общие запасы и список покупок. Клиенты Android и Desktop используют один REST API. После подтверждения покупки сервер добавляет новую партию в запасы дома.

## Запуск

### Backend

В корне репозитория подготовьте `.env` и задайте в нём локальные пароли PostgreSQL.

```bash
test -f .env || cp .env.example .env
docker compose up --build -d --wait
curl -fsS http://127.0.0.1:8080/health
```

Проверка должна вернуть `ok`. Повторный запуск с готовыми образами — `docker compose up -d --wait`. Для остановки используйте `docker compose stop`. Данные PostgreSQL и Kafka сохраняются в томах Compose.

[Swagger UI](http://127.0.0.1:8080/swagger) · [OpenAPI](server/household/src/main/resources/openapi/pantryflow.yaml)

### Desktop

Нужен JDK 17 с поддержкой графики. На Linux запускайте из терминала рабочего стола.

```bash
cd client
./gradlew -PdesktopOnly :desktopApp:run
```

Адрес сервера по умолчанию — `http://127.0.0.1:8080`.

### Android

Откройте каталог `client` в Android Studio с поддержкой AGP 9, установите Android SDK Platform 36 и запустите модуль `androidApp` на устройстве с Android 8 (API 26) или новее. Команда для сборки APK из каталога `client`:

```bash
./gradlew :androidApp:assembleDebug
```

Эмулятор обращается к backend по `http://10.0.2.2:8080`. Для физического телефона с включённой отладкой по USB выполните `adb reverse tcp:8080 tcp:8080` и укажите `http://127.0.0.1:8080` в разделе **Сервер**. Если изменили `HTTP_PORT`, подставьте его в адрес и в обе части команды `adb reverse`.

Создайте тестовый профиль прямо в приложении. На экране **Мои дома** доступен ID, по которому этот профиль можно открыть на втором устройстве. Для проверки с двумя профилями используйте код приглашения дома.

## Архитектура

| Сервис | Данные | База PostgreSQL |
| --- | --- | --- |
| Household | Профили, дома, участники и приглашения | `pantryflow_household` |
| Inventory | Продукты, партии и остатки | `pantryflow_inventory` |
| Shopping | Позиции списка и состояния покупок | `pantryflow_shopping` |

Nginx принимает REST-запросы и маршрутизирует их к сервисам. Сервисы проверяют существование домов и продуктов через gRPC. При проведении покупки Shopping сохраняет `PENDING` и событие outbox в одной транзакции. Inventory обрабатывает запрос из Kafka и публикует результат. Shopping показывает `PURCHASED` после подтверждения. Повторная доставка события обрабатывается по идентификатору покупки.

- `client/shared/src/commonMain` — Compose-экраны, состояние, валидация и Ktor REST-клиент для обеих платформ.
- `client/androidApp` и `client/desktopApp` — запуск общего интерфейса и локальные настройки. На Android ViewModel сохраняет состояние при пересоздании Activity.
- `server/household`, `server/inventory`, `server/shopping` — REST и gRPC-адаптеры, сценарии и хранилища сервисов.
- `server/contracts`, `server/platform`, `server/messaging` — Protobuf-контракты, общая серверная инфраструктура и обмен через Kafka.
- `deploy` — маршрутизация Nginx и инициализация баз. Flyway управляет схемами внутри сервисов.

Backend рассчитан на локальную демонстрацию. Профиль выбирается по ID, а Docker публикует REST и PostgreSQL на loopback-интерфейсе. При подключении к PostgreSQL с компьютера используйте `127.0.0.1:5433`, роль конкретного сервиса (`household`, `inventory` или `shopping`) и её пароль из `.env`.

## Проверка

Из корня репозитория:

```bash
(cd client && ./gradlew -PdesktopOnly :shared:desktopTest)
(cd server && ./gradlew ktlintCheck test)
python3 scripts/test_backend.py
```

Третий вызов проверяет сквозной сценарий с запущенным backend. Флаг `--inventory-outage` временно останавливает Inventory и проверяет восстановление. Используйте его на тестовом стенде.

[Сценарии для защиты](USE_CASES.md) · [Скриншоты Desktop](screens/desktop) · [Скриншоты Android](screens/android)
