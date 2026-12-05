# Лабораторная работа №4 и №5: Микросервисы и CI/CD

[![CI/CD Pipeline](https://github.com/denchiksos/lab4-microservices/actions/workflows/ci.yml/badge.svg)](https://github.com/denchiksos/lab4-microservices/actions/workflows/ci.yml)

## 📌 Описание проекта
Реализация микросервисной архитектуры для системы записи к врачу (Booking Service). Проект демонстрирует синхронное и асинхронное взаимодействие, паттерн Сага с компенсацией при сбоях, а также настроенный пайплайн CI/CD.

## 🏗 Архитектура и сервисы

Система состоит из 4 бизнес-сервисов:
1. **Order Service (booking-service)** (порт 8081) — создание записей, оркестрация Саги.
2. **Inventory Service (schedule-service)** (порт 8083) — управление расписанием врачей (резерв/отмена).
3. **Payment Service** (порт 8082) — обработка платежей.
4. **Notification Service** (порт 8084) — уведомления.

**Инфраструктура (в рамках лабы):**
* **WireMock** (порт 8090) — мок внешнего платежного шлюза (PSP).
* **API Gateway** — *замокан*. По условиям лабораторной работы клиент ходит напрямую в Order Service (единая точка входа).
* **Брокер сообщений** — вместо Kafka используется in-memory брокер (Spring ApplicationEvent) и HTTP-запросы.

### Схема целевой архитектуры
*(На схеме показана целевая архитектура с Kafka, Keycloak и БД. В рамках лабы инфраструктурные компоненты заменены на моки).*

![Архитектура системы](docs/architecture.png)

### Таблица взаимодействий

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

В системе реализован паттерн **Сага (Оркестрация)**. Главным оркестратором выступает `booking-service` (в коде — `OrderSaga`).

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

---

## ✅ Реализованные требования (ЛР №4)
* [x] **4 бизнес-сервиса** (Order, Inventory, Payment, Notification).
* [x] **Собственные хранилища данных** (H2 in-memory).
* [x] **3+ синхронных взаимодействия** (REST: Order -> Inventory, Order -> Payment, Order -> Notification).
* [x] **2+ асинхронных взаимодействия** (имитация брокера через Spring ApplicationEvent внутри Order, HTTP-уведомления).
* [x] **Сквозной сценарий с компенсацией** (Сага: при сбое оплаты откатывается резерв на складе).
* [x] **Идемпотентность** (обработка заголовка `Idempotency-Key` в Order Service).
* [x] **Единая модель ошибок** (RFC 7807 / Problem Details).
* [x] **Unit-тесты** (тест на компенсацию в Саге).

---

## 🚀 CI/CD Пайплайн (ЛР №5)
В проекте настроен CI/CD пайплайн с использованием **GitHub Actions**. 
- Конфигурация: `.github/workflows/ci.yml`
- Подробное описание: `docs/cicd.md`

**Что делает пайплайн:**
1. **Сборка и тесты (build-and-test):** При каждом `push` в ветку `main` запускается параллельная сборка всех 4 сервисов (матрица), прогоняются unit-тесты.
2. **Docker (docker-build-push):** Если тесты прошли, собираются Docker-образы и публикуются в GitHub Container Registry (`ghcr.io`).

---

## 🛠 Инструкция по локальному запуску
Запускать сервисы нужно в отдельных терминалах, строго в таком порядке:

1. **Запуск WireMock (мок платежного шлюза):**
   ```bash
   cd mocks/wiremock
   java -jar wiremock-standalone.jar --port 8090 --root-dir .
   2. **Запуск Inventory Service:**
   cd services/inventory-service
   mvn spring-boot:run

3. **Запуск Payment Service:**
   cd services/payment-service
   mvn spring-boot:run

4. **Запуск Notification Service:**
   cd services/notification-service
   mvn spring-boot:run

5. **Запуск Order Service:**
   cd services/order-service
   mvn spring-boot:run

---

## 🌐 Проверка работы (Веб-интерфейс)
После запуска всех сервисов, открой в браузере:
👉 **`http://localhost:8081`**

Ты увидишь красивый сайт медицинского центра с карточками врачей.
1. Нажми «Записаться».
2. Введи тестовые данные карты (например, `1111 2222 3333 4444`, срок `12/25`, CVV `123`).
3. Нажми «Оплатить». Тебя перекинет на страницу успеха, а в фоне сработает Сага.

*Также проверить API можно через файл `postman/collection.http` в VS Code (расширение REST Client).*

---

## 🧑‍💻 Запуск тестов
Для проверки бизнес-логики (компенсации в Саге):
   cd services/order-service
   mvn test

---
## 🔗 Навигация по репозиторию
* 📄 [Документация: Сценарии и архитектура](docs/demo-scenarios.md)
* 📄 [Документация: CI/CD](docs/cicd.md)
* 🧪 [Коллекция запросов для тестирования](postman/collection.http)
* 🎭 [Конфигурация моков WireMock](mocks/wiremock/mappings/)
* 🐳 [Docker Compose](docker-compose.yml)