package shop.dao;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import shop.model.CartItem;
import shop.model.Order;
import shop.model.Product;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class CartDao {

    private static final String SELECT_CART =
            "SELECT p.id, p.name, p.description, p.price, p.stock, p.image_url, p.active, c.quantity "
            + "FROM cart_items c JOIN products p ON p.id = c.product_id WHERE c.user_id = ? ORDER BY p.name";

    @Inject
    private Database db;

    public List<CartItem> items(long userId) throws SQLException {
        try (Connection c = db.get()) {
            return items(c, userId, false);
        }
    }

    private static List<CartItem> items(Connection c, long userId, boolean lock) throws SQLException {
        List<CartItem> list = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT_CART + (lock ? " FOR UPDATE" : ""))) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new CartItem(ProductDao.map(rs), rs.getInt("quantity")));
                }
            }
        }
        return list;
    }

    public int count(long userId) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT NVL(SUM(quantity), 0) FROM cart_items WHERE user_id = ?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Добавляет товар в корзину (или увеличивает количество). */
    public void add(long userId, long productId, int qty) throws SQLException, ShopException {
        try (Connection c = db.get()) {
            int stock;
            try (PreparedStatement ps = c.prepareStatement("SELECT stock FROM products WHERE id = ? AND active = 1")) {
                ps.setLong(1, productId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new ShopException("Товар не найден");
                    }
                    stock = rs.getInt(1);
                }
            }
            int inCart = 0;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT quantity FROM cart_items WHERE user_id = ? AND product_id = ?")) {
                ps.setLong(1, userId);
                ps.setLong(2, productId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        inCart = rs.getInt(1);
                    }
                }
            }
            if (inCart + qty > stock) {
                throw new ShopException("На складе только " + stock + " шт. этого товара");
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "MERGE INTO cart_items t USING (SELECT ? user_id, ? product_id, ? quantity FROM dual) s "
                    + "ON (t.user_id = s.user_id AND t.product_id = s.product_id) "
                    + "WHEN MATCHED THEN UPDATE SET t.quantity = t.quantity + s.quantity "
                    + "WHEN NOT MATCHED THEN INSERT (user_id, product_id, quantity) VALUES (s.user_id, s.product_id, s.quantity)")) {
                ps.setLong(1, userId);
                ps.setLong(2, productId);
                ps.setInt(3, qty);
                ps.executeUpdate();
            }
        }
    }

    /** Устанавливает количество; 0 и меньше — удаляет позицию. */
    public void setQuantity(long userId, long productId, int qty) throws SQLException {
        if (qty <= 0) {
            remove(userId, productId);
            return;
        }
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE cart_items SET quantity = ? WHERE user_id = ? AND product_id = ?")) {
            ps.setInt(1, qty);
            ps.setLong(2, userId);
            ps.setLong(3, productId);
            ps.executeUpdate();
        }
    }

    public void remove(long userId, long productId) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("DELETE FROM cart_items WHERE user_id = ? AND product_id = ?")) {
            ps.setLong(1, userId);
            ps.setLong(2, productId);
            ps.executeUpdate();
        }
    }

    public void clear(long userId) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("DELETE FROM cart_items WHERE user_id = ?")) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
    }

    /**
     * Покупка всего содержимого корзины одной транзакцией:
     * проверка остатков и баланса, списание денег и товара, создание заказа, очистка корзины.
     *
     * @return номер созданного заказа
     */
    public long checkout(long userId) throws SQLException, ShopException {
        try (Connection c = db.get()) {
            c.setAutoCommit(false);
            try {
                BigDecimal balance;
                try (PreparedStatement ps = c.prepareStatement("SELECT balance FROM app_users WHERE id = ? FOR UPDATE")) {
                    ps.setLong(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        balance = rs.getBigDecimal(1);
                    }
                }
                List<CartItem> cart = items(c, userId, true);
                if (cart.isEmpty()) {
                    throw new ShopException("Корзина пуста");
                }
                BigDecimal total = BigDecimal.ZERO;
                for (CartItem item : cart) {
                    Product p = item.product();
                    if (!p.active()) {
                        throw new ShopException("Товар «" + p.name() + "» больше не продаётся — уберите его из корзины");
                    }
                    if (p.stock() < item.quantity()) {
                        throw new ShopException("Товара «" + p.name() + "» на складе только " + p.stock() + " шт.");
                    }
                    total = total.add(item.getSubtotal());
                }
                if (balance.compareTo(total) < 0) {
                    throw new ShopException("Недостаточно средств: нужно " + total.toPlainString()
                            + " ₽, на балансе " + balance.toPlainString() + " ₽. Пополните кошелёк.");
                }

                long orderId;
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO orders (user_id, total) VALUES (?, ?)", new String[]{"ID"})) {
                    ps.setLong(1, userId);
                    ps.setBigDecimal(2, total);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        keys.next();
                        orderId = keys.getLong(1);
                    }
                }
                try (PreparedStatement ins = c.prepareStatement(
                        "INSERT INTO order_items (order_id, product_id, product_name, price, quantity) VALUES (?, ?, ?, ?, ?)");
                     PreparedStatement stock = c.prepareStatement("UPDATE products SET stock = stock - ? WHERE id = ?")) {
                    for (CartItem item : cart) {
                        Product p = item.product();
                        ins.setLong(1, orderId);
                        ins.setLong(2, p.id());
                        ins.setString(3, p.name());
                        ins.setBigDecimal(4, p.price());
                        ins.setInt(5, item.quantity());
                        ins.addBatch();
                        stock.setInt(1, item.quantity());
                        stock.setLong(2, p.id());
                        stock.addBatch();
                    }
                    ins.executeBatch();
                    stock.executeBatch();
                }
                try (PreparedStatement ps = c.prepareStatement("UPDATE app_users SET balance = balance - ? WHERE id = ?")) {
                    ps.setBigDecimal(1, total);
                    ps.setLong(2, userId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM cart_items WHERE user_id = ?")) {
                    ps.setLong(1, userId);
                    ps.executeUpdate();
                }
                c.commit();
                return orderId;
            } catch (SQLException | ShopException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    /** История заказов: одного пользователя или всех (userId == null). */
    public List<Order> orders(Long userId) throws SQLException {
        String sql = "SELECT o.id, u.username, o.total, o.created_at FROM orders o JOIN app_users u ON u.id = o.user_id"
                + (userId != null ? " WHERE o.user_id = ?" : "") + " ORDER BY o.id DESC";
        List<Order> list = new ArrayList<>();
        try (Connection c = db.get()) {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                if (userId != null) {
                    ps.setLong(1, userId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new Order(rs.getLong(1), rs.getString(2), rs.getBigDecimal(3),
                                rs.getTimestamp(4), new ArrayList<>()));
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT product_name, price, quantity FROM order_items WHERE order_id = ? ORDER BY id")) {
                for (Order o : list) {
                    ps.setLong(1, o.id());
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            o.items().add(new Order.OrderItem(rs.getString(1), rs.getBigDecimal(2), rs.getInt(3)));
                        }
                    }
                }
            }
        }
        return list;
    }
}
