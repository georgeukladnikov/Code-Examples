package shop.web;

import jakarta.inject.Inject;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import shop.dao.CartDao;
import shop.dao.UserDao;
import shop.model.User;

import java.io.IOException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Для каждого запроса: загружает текущего пользователя (с актуальным балансом),
 * проверяет права доступа по роли и CSRF-токен у POST-запросов.
 */
@WebFilter("/*")
public class SecurityFilter extends HttpFilter {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Logger LOG = Logger.getLogger(SecurityFilter.class.getName());

    @Inject
    private UserDao users;
    @Inject
    private CartDao carts;

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.startsWith("/static/")) {
            chain.doFilter(req, resp);
            return;
        }

        HttpSession session = req.getSession();
        if (session.getAttribute("csrf") == null) {
            byte[] b = new byte[24];
            RANDOM.nextBytes(b);
            session.setAttribute("csrf", HexFormat.of().formatHex(b));
        }

        User me = null;
        Long userId = (Long) session.getAttribute("userId");
        try {
            if (userId != null) {
                Optional<User> u = users.findById(userId);
                if (u.isPresent()) {
                    me = u.get();
                    req.setAttribute("me", me);
                    if (!me.isAdmin()) {
                        req.setAttribute("cartCount", carts.count(me.id()));
                    }
                } else {
                    session.removeAttribute("userId");
                }
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }

        boolean adminArea = path.startsWith("/admin");
        boolean userArea = path.equals("/cart") || path.equals("/wallet") || path.equals("/orders");
        if ((adminArea || userArea) && me == null) {
            String target = path + (req.getQueryString() != null ? "?" + req.getQueryString() : "");
            session.setAttribute("afterLogin", "GET".equals(req.getMethod()) ? target : "/");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        if (adminArea && !me.isAdmin()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Раздел доступен только администратору");
            return;
        }
        if (userArea && me.isAdmin()) {
            resp.sendRedirect(req.getContextPath() + "/admin/products");
            return;
        }

        if ("POST".equals(req.getMethod())) {
            String token = req.getParameter("csrf");
            if (token == null || !token.equals(session.getAttribute("csrf"))) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Форма устарела — обновите страницу и повторите");
                return;
            }
        }
        try {
            chain.doFilter(req, resp);
        } catch (IOException | ServletException | RuntimeException e) {
            LOG.log(Level.SEVERE, "Ошибка при обработке " + req.getMethod() + " " + path, e);
            throw e;
        }
    }
}
