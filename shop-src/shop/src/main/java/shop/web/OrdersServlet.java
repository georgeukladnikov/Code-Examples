package shop.web;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import shop.dao.CartDao;
import shop.dao.UserDao;

import java.io.IOException;
import java.sql.SQLException;

/** История покупок: своя — у покупателя, все заказы и пользователи — у администратора. */
@WebServlet({"/orders", "/admin/orders", "/admin/users"})
public class OrdersServlet extends BaseServlet {

    @Inject
    private CartDao carts;
    @Inject
    private UserDao users;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (req.getServletPath()) {
                case "/admin/users" -> {
                    req.setAttribute("users", users.findAll());
                    render(req, resp, "admin/users");
                }
                case "/admin/orders" -> {
                    req.setAttribute("orders", carts.orders(null));
                    render(req, resp, "admin/orders");
                }
                default -> {
                    req.setAttribute("orders", carts.orders(me(req).id()));
                    render(req, resp, "orders");
                }
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }
}
