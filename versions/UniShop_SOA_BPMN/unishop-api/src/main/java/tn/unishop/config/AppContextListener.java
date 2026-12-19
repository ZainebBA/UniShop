package tn.unishop.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/** Construit l'AppContext au démarrage de l'application et le publie dans le ServletContext. */
@WebListener
public class AppContextListener implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent event) {
        DatabaseConfig config = DatabaseConfig.load();
        event.getServletContext().log("UniShop : initialisation avec " + config);
        event.getServletContext().setAttribute(AppContext.ATTRIBUTE,
                new AppContext(new DriverManagerConnectionFactory(config)));
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        event.getServletContext().removeAttribute(AppContext.ATTRIBUTE);
    }
}
