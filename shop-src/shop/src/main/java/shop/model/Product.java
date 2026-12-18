package shop.model;

import java.math.BigDecimal;

/** Товар. Геттеры getXxx() нужны для Expression Language в JSPX. */
public record Product(long id, String name, String description, BigDecimal price, int stock,
                      String imageUrl, boolean active) {

    public long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    public String getImageUrl() { return imageUrl; }
    public boolean isActive() { return active; }
}
