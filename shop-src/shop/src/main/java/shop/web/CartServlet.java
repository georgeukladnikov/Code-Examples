package shop.web;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import shop.dao.CartDao;
import shop.dao.ShopException;
import shop.model.CartItem;
import shop.model.User;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

/** Корзина покупателя: добавить, изменить количество, убрать, очистить, купить всё. */
@WebServlet("/cart")
public class CartServlet extends BaseServlet {

    @Inject
    private CartDao carts;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            List<CartItem> items = carts.items(me(req).id());
            BigDecimal total = items.stream().map(CartItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            req.setAttribute("items", items);
            req.setAttribute("total", total);
            req.setAttribute("enoughMoney", me(req).balance().compareTo(total) >= 0);
            req.setAttribute("allAvailable", items.stream().allMatch(CartItem::isAvailable));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        render(req, resp, "cart");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User me = me(req);
        long productId = parseLong(req.getParameter("productId"), -1);
        String back = "/cart";
        try {
            switch (trim(req.getParameter("action"))) {
                case "add" -> {
                    int qty = Math.max(1, parseInt(req.getParameter("qty"), 1));
                    carts.add(me.id(), productId, qty);
                    flash(req, "ok", "Товар добавлен в корзину");
                    String from = req.getParameter("from");
                    back = from != null && from.startsWith("/") && !from.startsWith("//") ? from : "/";
                }
                case "update" -> {
                    carts.setQuantity(me.id(), productId, parseInt(req.getParameter("qty"), 1));
                    flash(req, "ok", "Количество обновлено");
                }
                case "remove" -> {
                    carts.remove(me.id(), productId);
                    flash(req, "ok", "Товар убран из корзины");
                }
                case "clear" -> {
                    carts.clear(me.id());
                    flash(req, "ok", "Корзина очищена");
                }
                case "checkout" -> {
                    long orderId = carts.checkout(me.id());
                    flash(req, "ok", "Покупка совершена! Заказ №" + orderId + " оформлен, деньги списаны с кошелька.");
                    back = "/orders";
                }
                default -> flash(req, "error", "Неизвестное действие");
            }
        } catch (ShopException e) {
            flash(req, "error", e.getMessage());
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        redirect(req, resp, back);
    }
}
