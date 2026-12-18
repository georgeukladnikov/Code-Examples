package shop.model;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/** Заказ с позициями. Геттеры getXxx() нужны для Expression Language в JSPX. */
public record Order(long id, String username, BigDecimal total, Date createdAt, List<OrderItem> items) {

    public long getId() { return id; }
    public String getUsername() { return username; }
    public BigDecimal getTotal() { return total; }
    public Date getCreatedAt() { return createdAt; }
    public List<OrderItem> getItems() { return items; }

    public record OrderItem(String productName, BigDecimal price, int quantity) {

        public String getProductName() { return productName; }
        public BigDecimal getPrice() { return price; }
        public int getQuantity() { return quantity; }

        public BigDecimal getSubtotal() {
            return price.multiply(BigDecimal.valueOf(quantity));
        }
    }
}
