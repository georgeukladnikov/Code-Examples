package shop.web;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import shop.dao.ProductDao;
import shop.model.Product;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Optional;

/**
 * CRUD товаров (только администратор):
 * GET  /admin/products            — список
 * GET  /admin/products/new        — форма создания
 * GET  /admin/products/edit?id=N  — форма редактирования
 * POST /admin/products/save       — создать / обновить
 * POST /admin/products/delete     — удалить
 */
@WebServlet({"/admin", "/admin/products", "/admin/products/*"})
public class AdminProductServlet extends BaseServlet {

    @Inject
    private ProductDao products;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String action = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            switch (action) {
                case "/new" -> {
                    req.setAttribute("product", new Product(0, "", "", null, 0, "", true));
                    render(req, resp, "admin/product-form");
                }
                case "/edit" -> {
                    Optional<Product> p = products.findById(parseLong(req.getParameter("id"), -1));
                    if (p.isEmpty()) {
                        flash(req, "error", "Товар не найден");
                        redirect(req, resp, "/admin/products");
                        return;
                    }
                    req.setAttribute("product", p.get());
                    render(req, resp, "admin/product-form");
                }
                case "", "/" -> {
                    if ("/admin".equals(req.getServletPath())) {
                        redirect(req, resp, "/admin/products");
                        return;
                    }
                    String q = trim(req.getParameter("q"));
                    req.setAttribute("q", q);
                    req.setAttribute("products", products.findAll(false, q));
                    render(req, resp, "admin/products");
                }
                default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String action = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            switch (action) {
                case "/save" -> save(req, resp);
                case "/delete" -> {
                    long id = parseLong(req.getParameter("id"), -1);
                    if (products.delete(id)) {
                        flash(req, "ok", "Товар №" + id + " удалён");
                    } else {
                        flash(req, "error", "Товар не найден");
                    }
                    redirect(req, resp, "/admin/products");
                }
                default -> resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }

    private void save(HttpServletRequest req, HttpServletResponse resp)
            throws SQLException, ServletException, IOException {
        long id = parseLong(req.getParameter("id"), 0);
        String name = trim(req.getParameter("name"));
        String description = trim(req.getParameter("description"));
        String priceText = trim(req.getParameter("price")).replace(',', '.').replace(" ", "");
        String stockText = trim(req.getParameter("stock"));
        String imageUrl = trim(req.getParameter("imageUrl"));
        boolean active = req.getParameter("active") != null;

        StringBuilder errors = new StringBuilder();
        BigDecimal price = null;
        int stock = -1;
        if (name.isEmpty() || name.length() > 200) {
            errors.append("Название обязательно (до 200 символов). ");
        }
        if (description.length() > 2000) {
            errors.append("Описание — не длиннее 2000 символов. ");
        }
        try {
            price = new BigDecimal(priceText);
            if (price.signum() < 0 || price.scale() > 2 || price.compareTo(new BigDecimal("9999999999")) > 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            price = null;
            errors.append("Цена — неотрицательное число, не более 2 знаков после запятой. ");
        }
        try {
            stock = Integer.parseInt(stockText);
        } catch (NumberFormatException e) {
            // обработано ниже
        }
        if (stock < 0) {
            errors.append("Остаток — целое неотрицательное число. ");
        }
        if (!imageUrl.isEmpty() && (imageUrl.length() > 500 || !imageUrl.matches("(?i)https?://\\S+"))) {
            errors.append("Ссылка на картинку должна начинаться с http:// или https://. ");
        }

        Product p = new Product(id, name, description, price, Math.max(stock, 0), imageUrl, active);
        if (!errors.isEmpty()) {
            req.setAttribute("error", errors.toString().trim());
            req.setAttribute("product", p);
            req.setAttribute("priceText", req.getParameter("price"));
            req.setAttribute("stockText", stockText);
            render(req, resp, "admin/product-form");
            return;
        }
        if (id == 0) {
            products.create(p);
            flash(req, "ok", "Товар «" + name + "» добавлен");
        } else if (products.update(p)) {
            flash(req, "ok", "Товар «" + name + "» сохранён");
        } else {
            flash(req, "error", "Товар не найден");
        }
        redirect(req, resp, "/admin/products");
    }
}
