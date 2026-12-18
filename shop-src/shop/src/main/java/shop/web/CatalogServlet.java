package shop.web;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import shop.dao.ProductDao;

import java.io.IOException;
import java.sql.SQLException;

/** Витрина магазина — доступна всем. */
@WebServlet({"", "/catalog"})
public class CatalogServlet extends BaseServlet {

    @Inject
    private ProductDao products;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String q = trim(req.getParameter("q"));
        try {
            req.setAttribute("products", products.findAll(true, q));
        } catch (SQLException e) {
            throw new ServletException(e);
        }
        req.setAttribute("q", q);
        render(req, resp, "catalog");
    }
}
