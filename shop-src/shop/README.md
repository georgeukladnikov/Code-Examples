# ТехноМаркет — интернет-магазин на Jakarta EE (JSPX + GlassFish 8 + Oracle AI Database 26ai Free)

Адрес: http://localhost:8080/shop/

| Логин | Пароль   | Роль |
|-------|----------|------|
| admin | admin123 | администратор: CRUD товаров, все заказы, список пользователей |
| user  | user123  | покупатель: корзина, покупка, пополнение кошелька, свои заказы |

Новые покупатели регистрируются сами (`/register`).

## Установка с нуля

1. База (схема `SHOP` / пароль `shop123` в PDB `FREEPDB1`):
   ```powershell
   cd db
   $env:NLS_LANG = "AMERICAN_AMERICA.AL32UTF8"
   sqlplus system/1234567@localhost:1521/freepdb1 "@01_create_user.sql"
   sqlplus shop/shop123@localhost:1521/freepdb1 "@02_schema.sql"
   ```
2. Сборка и деплой: `powershell -ExecutionPolicy Bypass -File deploy.ps1`
   (Maven-сборка, деплой WAR, перезапуск домена domain1).

Пул соединений объявлен в коде (`@DataSourceDefinition` в `Database.java`), драйвер ojdbc17
лежит внутри WAR — в консоли GlassFish ничего настраивать не нужно. Учётки admin/user
создаёт приложение при старте, если их нет.

## Устройство

- `shop.model` — User, Product, CartItem, Order
- `shop.dao` — JDBC-доступ к Oracle; покупка (`CartDao.checkout`) — одна транзакция с блокировкой
  строк (`FOR UPDATE`): проверка остатков и баланса → заказ → списание товара и денег → очистка корзины
- `shop.web` — сервлеты-контроллеры; `SecurityFilter` проверяет вход, роль и CSRF-токен
- `WEB-INF/views/*.jspx` — страницы, `WEB-INF/tags/*.tagx` — макет, формат денег, список заказов
- Пароли хранятся как PBKDF2-хеш с солью
