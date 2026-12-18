package shop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import shop.model.User;

import java.io.IOException;

/** Общие помощники для контроллеров. */
public abstract class BaseServlet extends HttpServlet {

    protected static void render(HttpServletRequest req, HttpServletResponse resp, String view)
            throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/views/" + view + ".jspx").forward(req, resp);
    }

    protected static void redirect(HttpServletRequest req, HttpServletResponse resp, String path) throws IOException {
        resp.sendRedirect(req.getContextPath() + path);
    }

    /** Сообщение, которое покажется на следующей странице (после редиректа). */
    protected static void flash(HttpServletRequest req, String type, String message) {
        req.getSession().setAttribute("flashType", type);
        req.getSession().setAttribute("flash", message);
    }

    protected static User me(HttpServletRequest req) {
        return (User) req.getAttribute("me");
    }

    protected static long parseLong(String s, long def) {
        try {
            return s == null ? def : Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    protected static int parseInt(String s, int def) {
        try {
            return s == null ? def : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    protected static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
