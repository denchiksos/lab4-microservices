# Лабораторная работа №4: Реализация микросервисов
[![CI/CD Pipeline](https://github.com/denchiksos/lab4-microservices/actions/workflows/ci.yml/badge.svg)](https://github.com/denchiksos/lab4-microservices/actions/workflows/ci.yml)
## 📌 Описание проекта
Реализация микросервисной архитектуры для системы интернет-магазина. Проект демонстрирует синхронное и асинхронное взаимодействие, а также паттерн Сага с компенсацией при сбоях.

## 🏗 Архитектура и сервисы
Система состоит из 4 бизнес-сервисов:
1. **Order Service** (порт 8081) — создание заказов, оркестрация Саги.
2. **Inventory Service** (порт 8083) — управление складом (резерв/отмена).
3. **Payment Service** (порт 8082) — обработка платежей.
4. **Notification Service** (порт 8084) — уведомления.

**Инфраструктура:**
* **WireMock** (порт 8090) — мок внешнего платежного шлюза (PSP).
* **API Gateway** — *замокан*. По условиям лабораторной работы клиент ходит напрямую в Order Service (единая точка входа).
## 🏗 Детальная архитектура системы

Ниже представлена схема взаимодействия компонентов. 
*(Так как в рамках лабораторной работы инфраструктура (Kafka, Keycloak, PostgreSQL) была заменена на моки и in-memory решения, схема показывает целевую архитектуру проекта).*

![Архитектура системы](docs/architecture.png)

### Взаимодействие сервисов:
| Сервис | Взаимодействует с | Протокол | Описание |
| :--- | :--- | :--- | :--- |
| **Клиент** | API Gateway | HTTPS / REST | Отправка запросов на запись |
| **API Gateway** | booking-service (Order) | REST | Маршрутизация запросов |
| **booking-service** | payment-service | REST (синхронно) | Запрос на оплату |
| **booking-service** | Kafka (в лабе — in-memory) | Асинхронно | Публикация события `booking.confirmed` |
| **payment-service** | Kafka (в лабе — in-memory) | Асинхронно | Публикация события `payment.completed` / `payment.failed` |
| **notification-service**| Kafka (в лабе — in-memory) | Асинхронно | Чтение события и отправка Email |

---

## 🔄 Паттерн Сага (Сквозной сценарий)

В системе реализован паттерн **Сага (Оркестрация)**. Главным оркестратором выступает `booking-service` (в нашем коде — `OrderSaga`).

### 1. Успешный сценарий (Happy Path)
1. Клиент отправляет `POST /bookings`.
2. `booking-service` вызывает `payment-service` (синхронно).
3. `payment-service` успешно проводит платеж и отправляет событие `payment.completed`.
4. `booking-service` получает подтверждение и отправляет событие `booking.confirmed`.
5. `notification-service` ловит событие и отправляет Email клиенту.

![Успешный сценарий](docs/saga-success.png)

### 2. Сценарий сбоя и компенсация
1. Клиент отправляет `POST /bookings`.
2. `booking-service` вызывает `payment-service`.
3. `payment-service` возвращает ошибку (отказ банка) и отправляет событие `payment.failed`.
4. **Компенсация:** `booking-service` отменяет бронирование (снимает блокировку мест) и меняет статус на `CANCELLED`.
5. Клиент получает ошибку.

![Сценарий сбоя](docs/saga-fail.png)
## ✅ Реализованные требования
* [x] **4 бизнес-сервиса** (Order, Inventory, Payment, Notification).
* [x] **Собственные хранилища данных** (H2 in-memory).
* [x] **3+ синхронных взаимодействия** (REST: Order -> Inventory, Order -> Payment, Order -> Notification).
* [x] **2+ асинхронных взаимодействия** (имитация брокера через Spring ApplicationEvent внутри Order, HTTP-уведомления).
* [x] **Сквозной сценарий с компенсацией** (Сага: при сбое оплаты откатывается резерв на складе).
* [x] **Идемпотентность** (обработка заголовка `Idempotency-Key` в Order Service).
* [x] **Единая модель ошибок** (RFC 7807 / Problem Details).
* [x] **Unit-тесты** (тест на компенсацию в Саге).

## 🚀 Инструкция по локальному запуску
Запускать сервисы нужно в отдельных терминалах, строго в таком порядке:

1. **Запуск WireMock (мок платежного шлюза):**
   ```bash
   cd mocks/wiremock
   java -jar wiremock-standalone.jar --port 8090 --root-dir .
   
---
## 🌐 Проверка работы через браузер (или Postman)

Так как API Gateway в данной реализации замокан, клиент обращается напрямую к сервисам по следующим адресам. Вы можете открыть эти ссылки в браузере (для GET-запросов) или использовать Postman/REST Client для POST-запросов.

### 1. Проверка склада (Inventory Service)
* **Ссылка:** `http://localhost:8083/api/inventory/stock`
* **Метод:** GET
* **Что увидите:** JSON с текущими остатками товаров (например, `{"SKU-1":100, "SKU-2":50}`).

### 2. Создание заказа (Order Service)
* **Ссылка:** `http://localhost:8081/api/orders`
* **Метод:** POST
* **Заголовки:** 
  * `Content-Type: application/json`
  * `Idempotency-Key: test-key-123` (обязательно для защиты от дублей)
* **Тело запроса (JSON):**
  ```json
  {
    "customerId": "patient-1",
    "items": [
      { "sku": "SKU-1", "quantity": 2, "price": 250.00 }
    ]
  }

## 🔗 Навигация по репозиторию

* 📄 [Документация: Сценарии и архитектура](docs/demo-scenarios.md) — подробное описание успешного и провального сценариев.
* 🧪 [Коллекция запросов для тестирования](postman/collection.http) — файл для проверки API в VS Code (REST Client).
* 🎭 [Конфигурация моков WireMock](mocks/wiremock/mappings/) — JSON-правила для имитации платежного шлюза.
* 🐳 [Docker Compose](docker-compose.yml) — конфигурация для развертывания всей инфраструктуры.

### Исходный код сервисов:
* 🛒 [Order Service](services/order-service) — оркестрация Саги, управление заказами.
* 📦 [Inventory Service](services/inventory-service) — резервирование товаров.
* 💳 [Payment Service](services/payment-service) — обработка платежей.
* ✉️ [Notification Service](services/notification-service) — отправка уведомлений.
## 🚀 CI/CD Пайплайн
В проекте настроен CI/CD пайплайн с использованием **GitHub Actions**. 
- Конфигурация: [`.github/workflows/ci.yml`](.github/workflows/ci.yml)
- Подробное описание: [`docs/cicd.md`](docs/cicd.md)
- Пайплайн автоматически собирает все 4 сервиса, запускает тесты и публикует Docker-образы в GitHub Container Registry (GHCR) при каждом `push` в ветку `main`.