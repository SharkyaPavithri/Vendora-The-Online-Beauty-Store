# Vendora

Beauty e-commerce storefront with admin, supplier, and delivery panels.

Open http://localhost:8080/Vendora.

## Run

Requires **Java 17+** and **Maven**.

```bash
mvn spring-boot:run
```

Then open:

| Page | URL |
|------|-----|
| Home | http://localhost:8080/Vendora/ |
| Shop | http://localhost:8080/Vendora/shop |
| Login | http://localhost:8080/Vendora/login |
| Admin | http://localhost:8080/Vendora/admin |
| H2 console | http://localhost:8080/Vendora/h2-console |

JDBC URL: `jdbc:h2:file:./data/vendora`

### Demo accounts

| Email | Password | Role |
|-------|----------|------|
| admin@vendora.lk | admin123 | Admin |
| supplier@vendora.lk | supplier123 | Supplier |
| delivery@vendora.lk | delivery123 | Delivery agent |

## MySQL profile

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

The UI is **desktop/laptop only** (min width 1024px).
