import config.HibernateConfig;
import model.Contact;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import service.ContactService;

import java.util.List;

/* Описание (2026): Первый запуск проекта (этап 1 плана): Spring-контекст без веба — сохранить запись через сервис и
 * вывести все. С 2026 года — контакт личной CRM вместо сотрудника. Пишет в настоящую базу; сам сервер приложения —
 * AppInitializer (WAR в Tomcat). */
public class App {
    public static void main(String[] args) {
        System.out.println("----- STARTING APPLICATION -----");

        ApplicationContext context = new AnnotationConfigApplicationContext(HibernateConfig.class);

        // ВАЖНО: Теперь мы просим у Спринга не DAO, а СЕРВИС!
        // Мы говорим: "Дай нам менеджера, а не рабочего"
        ContactService contactService = context.getBean(ContactService.class);

        // Создаем контакт (2026: without an email - it is optional now, so a second run does not hit the
        // uniqueness check)
        Contact newContact = new Contact("Petr", "Petrov", null, "+375 29 000-00-00", "Example Ltd");

        System.out.println("Creating contact via Service...");

        // Вызываем метод бизнес-логики
        contactService.createContact(newContact);

        System.out.println("Contact created!");

        // Проверяем через сервис
        List<Contact> allContacts = contactService.searchContacts(null, null);
        for (Contact contact : allContacts) {
            System.out.println("Found: " + contact.getFirstName() + " (" + contact.getPhone() + ")");
        }
    }
}
