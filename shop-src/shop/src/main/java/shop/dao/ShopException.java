package shop.dao;

/** Ошибка бизнес-логики, текст которой можно показать пользователю. */
public class ShopException extends Exception {
    public ShopException(String message) {
        super(message);
    }
}
