package shop.model;

import java.io.Serializable;
import java.math.BigDecimal;

/** Пользователь. Геттеры getXxx() нужны для Expression Language в JSPX. */
public record User(long id, String username, String role, BigDecimal balance) implements Serializable {

    public static final String ADMIN = "ADMIN";
    public static final String USER = "USER";

    public long getId() { return id; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
    public BigDecimal getBalance() { return balance; }

    public boolean isAdmin() {
        return ADMIN.equals(role);
    }
}
