package shop.model;

import java.math.BigDecimal;

/** Позиция корзины. Геттеры getXxx() нужны для Expression Language в JSPX. */
public record CartItem(Product product, int quantity) {

    public Product getProduct() { return product; }
    public int getQuantity() { return quantity; }

    public BigDecimal getSubtotal() {
        return product.price().multiply(BigDecimal.valueOf(quantity));
    }

    /** Товара хватает на складе и он не снят с продажи. */
    public boolean isAvailable() {
        return product.active() && product.stock() >= quantity;
    }
}
