package shop.web;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import shop.dao.UserDao;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

/** Кошелёк: пополнение баланса (заглушка — деньги зачисляются мгновенно). */
@WebServlet("/wallet")
public class WalletServlet extends BaseServlet {

    private static final BigDecimal MAX = new BigDecimal("1000000");

    @Inject
    private UserDao users;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("presets", List.of(500, 1000, 5000, 10000, 50000, 100000));
        render(req, resp, "wallet");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        BigDecimal amount;
        try {
            amount = new BigDecimal(trim(req.getParameter("amount")).replace(',', '.').replace(" ", ""));
        } catch (NumberFormatException e) {
            amount = null;
        }
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX) > 0 || amount.scale() > 2) {
            flash(req, "error", "Введите сумму от 0,01 до 1 000 000 ₽ (не более двух знаков после запятой)");
        } else {
            try {
                users.topUp(me(req).id(), amount);
            } catch (SQLException e) {
                throw new ServletException(e);
            }
            flash(req, "ok", "Кошелёк пополнен на " + amount.toPlainString() + " ₽");
        }
        redirect(req, resp, "/wallet");
    }
}
