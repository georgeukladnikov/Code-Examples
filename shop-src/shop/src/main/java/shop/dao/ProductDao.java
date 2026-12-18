package shop.dao;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import shop.model.Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ProductDao {

    private static final String COLS = "id, name, description, price, stock, image_url, active";

    @Inject
    private Database db;

    static Product map(ResultSet rs) throws SQLException {
        return new Product(rs.getLong("id"), rs.getString("name"), rs.getString("description"),
                rs.getBigDecimal("price"), rs.getInt("stock"), rs.getString("image_url"), rs.getInt("active") == 1);
    }

    /** Все товары (для администратора) или только активные (для витрины). */
    public List<Product> findAll(boolean onlyActive, String search) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT " + COLS + " FROM products WHERE 1 = 1");
        if (onlyActive) {
            sql.append(" AND active = 1");
        }
        boolean hasSearch = search != null && !search.isBlank();
        if (hasSearch) {
            sql.append(" AND (LOWER(name) LIKE ? OR LOWER(description) LIKE ?)");
        }
        sql.append(" ORDER BY id");
        List<Product> list = new ArrayList<>();
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            if (hasSearch) {
                String like = "%" + search.trim().toLowerCase() + "%";
                ps.setString(1, like);
                ps.setString(2, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }
        return list;
    }

    public Optional<Product> findById(long id) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM products WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public void create(Product p) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO products (name, description, price, stock, image_url, active) VALUES (?, ?, ?, ?, ?, ?)")) {
            fill(ps, p);
            ps.executeUpdate();
        }
    }

    public boolean update(Product p) throws SQLException {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE products SET name = ?, description = ?, price = ?, stock = ?, image_url = ?, active = ? WHERE id = ?")) {
            fill(ps, p);
            ps.setLong(7, p.id());
            return ps.executeUpdate() == 1;
        }
    }

    public boolean delete(long id) throws SQLException {
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement("DELETE FROM products WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() == 1;
        }
    }

    private static void fill(PreparedStatement ps, Product p) throws SQLException {
        ps.setString(1, p.name());
        if (p.description() == null || p.description().isBlank()) {
            ps.setNull(2, Types.VARCHAR);
        } else {
            ps.setString(2, p.description());
        }
        ps.setBigDecimal(3, p.price());
        ps.setInt(4, p.stock());
        if (p.imageUrl() == null || p.imageUrl().isBlank()) {
            ps.setNull(5, Types.VARCHAR);
        } else {
            ps.setString(5, p.imageUrl());
        }
        ps.setInt(6, p.active() ? 1 : 0);
    }
}
