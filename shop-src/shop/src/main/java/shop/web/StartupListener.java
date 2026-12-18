package shop.web;

import jakarta.inject.Inject;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import shop.dao.UserDao;
import shop.model.User;

import java.util.logging.Level;
import java.util.logging.Logger;

/** При первом запуске создаёт учётные записи admin/admin123 и user/user123. */
@WebListener
public class StartupListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(StartupListener.class.getName());

    @Inject
    private UserDao users;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        try {
            if (!users.exists("admin")) {
                users.create("admin", "admin123", User.ADMIN);
                LOG.info("Создан администратор admin / admin123");
            }
            if (!users.exists("user")) {
                users.create("user", "user123", User.USER);
                LOG.info("Создан пользователь user / user123");
            }
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Не удалось создать начальных пользователей — проверьте подключение к БД", e);
        }
    }
}
