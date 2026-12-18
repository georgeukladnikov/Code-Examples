package shop.dao;

import jakarta.annotation.Resource;
import jakarta.annotation.sql.DataSourceDefinition;
import jakarta.enterprise.context.ApplicationScoped;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Пул соединений с Oracle AI Database Free (PDB FREEPDB1, схема SHOP).
 * Пул объявлен прямо в приложении, поэтому в GlassFish ничего настраивать не нужно.
 */
@DataSourceDefinition(
        name = "java:app/jdbc/shop",
        className = "oracle.jdbc.pool.OracleDataSource",
        url = "jdbc:oracle:thin:@//localhost:1521/FREEPDB1",
        user = "shop",
        password = "shop123",
        minPoolSize = 1,
        maxPoolSize = 20)
@ApplicationScoped
public class Database {

    @Resource(lookup = "java:app/jdbc/shop")
    private DataSource dataSource;

    public Connection get() throws SQLException {
        return dataSource.getConnection();
    }
}
