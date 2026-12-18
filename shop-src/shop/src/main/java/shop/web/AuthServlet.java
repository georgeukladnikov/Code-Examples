package shop.web;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import shop.dao.ShopException;
import shop.dao.UserDao;
import shop.model.User;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

/** Вход, регистрация и выход. */
@WebServlet({"/login", "/register", "/logout"})
public class AuthServlet extends BaseServlet {

    @Inject
    private UserDao users;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        switch (req.getServletPath()) {
            case "/register" -> render(req, resp, "register");
            case "/logout" -> redirect(req, resp, "/");
            default -> render(req, resp, "login");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            switch (req.getServletPath()) {
                case "/register" -> register(req, resp);
                case "/logout" -> {
                    req.getSession().invalidate();
                    redirect(req, resp, "/");
                }
                default -> login(req, resp);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void login(HttpServletRequest req, HttpServletResponse resp)
            throws SQLException, ServletException, IOException {
        String username = trim(req.getParameter("username"));
        Optional<User> user = users.authenticate(username, req.getParameter("password") == null ? "" : req.getParameter("password"));
        if (user.isEmpty()) {
            req.setAttribute("error", "Неверное имя пользователя или пароль");
            req.setAttribute("username", username);
            render(req, resp, "login");
            return;
        }
        String target = (String) req.getSession().getAttribute("afterLogin");
        startSession(req, user.get());
        flash(req, "ok", "Добро пожаловать, " + user.get().username() + "!");
        if (user.get().isAdmin()) {
            redirect(req, resp, target != null && target.startsWith("/admin") ? target : "/admin/products");
        } else {
            redirect(req, resp, target != null && !target.startsWith("/admin") ? target : "/");
        }
    }

    private void register(HttpServletRequest req, HttpServletResponse resp)
            throws SQLException, ServletException, IOException {
        String username = trim(req.getParameter("username"));
        String password = req.getParameter("password") == null ? "" : req.getParameter("password");
        String password2 = req.getParameter("password2") == null ? "" : req.getParameter("password2");
        String error = null;
        if (!username.matches("[\\p{L}\\p{N}_.-]{3,50}")) {
            error = "Имя: от 3 до 50 символов — буквы, цифры, _ . -";
        } else if (password.length() < 6) {
            error = "Пароль должен быть не короче 6 символов";
        } else if (!password.equals(password2)) {
            error = "Пароли не совпадают";
        }
        if (error == null) {
            try {
                User user = users.create(username, password, User.USER);
                startSession(req, user);
                flash(req, "ok", "Регистрация прошла успешно. Пополните кошелёк и делайте покупки!");
                redirect(req, resp, "/");
                return;
            } catch (ShopException e) {
                error = e.getMessage();
            }
        }
        req.setAttribute("error", error);
        req.setAttribute("username", username);
        render(req, resp, "register");
    }

    /** Новая сессия после входа (защита от фиксации сессии). */
    private static void startSession(HttpServletRequest req, User user) {
        HttpSession old = req.getSession();
        String csrf = (String) old.getAttribute("csrf");
        req.changeSessionId();
        HttpSession session = req.getSession();
        session.removeAttribute("afterLogin");
        session.setAttribute("userId", user.id());
        session.setAttribute("csrf", csrf);
    }
}
