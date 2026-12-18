package shop.dao;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import shop.model.User;
import shop.util.Passwords;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class UserDao {

    private static final String COLS = "id, username, role, balance";

    @Inject
    private Database db;

    private static User map(ResultSet rs) throws SQLException {
        return new User(rs.getLong("id"), rs.getString("username"), rs.getString("role"), rs.getBigDecimal("balance"));
    }

    public Optional<User> findById(long id) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM app_users WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    /** Возвращает пользователя, если логин и пароль верны. */
    public Optional<User> authenticate(String username, String password) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT " + COLS + ", password_hash FROM app_users WHERE LOWER(username) = LOWER(?)")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && Passwords.verify(password, rs.getString("password_hash"))) {
                    return Optional.of(map(rs));
                }
            }
        }
        return Optional.empty();
    }

    public User create(String username, String password, String role) throws SQLException, ShopException {
        try (Connection c = db.get()) {
            try (PreparedStatement chk = c.prepareStatement("SELECT 1 FROM app_users WHERE LOWER(username) = LOWER(?)")) {
                chk.setString(1, username);
                try (ResultSet rs = chk.executeQuery()) {
                    if (rs.next()) {
                        throw new ShopException("Пользователь с таким именем уже существует");
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO app_users (username, password_hash, role) VALUES (?, ?, ?)", new String[]{"ID"})) {
                ps.setString(1, username);
                ps.setString(2, Passwords.hash(password));
                ps.setString(3, role);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    return new User(keys.getLong(1), username, role, BigDecimal.ZERO);
                }
            } catch (SQLIntegrityConstraintViolationException e) {
                throw new ShopException("Пользователь с таким именем уже существует");
            }
        }
    }

    public boolean exists(String username) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM app_users WHERE LOWER(username) = LOWER(?)")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<User> findAll() throws SQLException {
        List<User> list = new ArrayList<>();
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM app_users ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    /** Пополнение баланса (заглушка платёжной системы: деньги зачисляются сразу). */
    public void topUp(long userId, BigDecimal amount) throws SQLException {
        try (Connection c = db.get()) {
            c.setAutoCommit(false);
            try (PreparedStatement upd = c.prepareStatement("UPDATE app_users SET balance = balance + ? WHERE id = ?");
                 PreparedStatement log = c.prepareStatement("INSERT INTO balance_topups (user_id, amount) VALUES (?, ?)")) {
                upd.setBigDecimal(1, amount);
                upd.setLong(2, userId);
                upd.executeUpdate();
                log.setLong(1, userId);
                log.setBigDecimal(2, amount);
                log.executeUpdate();
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        }
    }
}
