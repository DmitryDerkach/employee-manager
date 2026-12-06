package dao;

import model.Contact;
import model.Interaction;
import model.InteractionType;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.hibernate5.HibernateTransactionManager;
import org.springframework.orm.hibernate5.LocalSessionFactoryBean;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/* Описание (2026): модульный тест DAO на настоящем Hibernate и встроенной базе H2 (режим PostgreSQL) — без Docker:
 * HQL поиска (текст, тег, буквальные % и _), список тегов, журнал и его порядок, @Formula «последний контакт»,
 * каскадное удаление. Конфигурация как HibernateConfig, только база другая. */
class DaoH2Test {

    @Configuration
    @EnableTransactionManagement
    @ComponentScan("dao")
    static class H2Config {
        @Bean
        public DataSource dataSource() {
            DriverManagerDataSource dataSource = new DriverManagerDataSource();
            dataSource.setDriverClassName("org.h2.Driver");
            dataSource.setUrl("jdbc:h2:mem:crm;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
            dataSource.setUsername("sa");
            return dataSource;
        }

        @Bean
        public LocalSessionFactoryBean sessionFactory() {
            LocalSessionFactoryBean sessionFactory = new LocalSessionFactoryBean();
            sessionFactory.setDataSource(dataSource());
            sessionFactory.setPackagesToScan("model");
            Properties properties = new Properties();
            properties.put("hibernate.dialect", "org.hibernate.dialect.H2Dialect");
            properties.put("hibernate.hbm2ddl.auto", "create-drop");
            sessionFactory.setHibernateProperties(properties);
            return sessionFactory;
        }

        @Bean
        public HibernateTransactionManager transactionManager() {
            HibernateTransactionManager transactionManager = new HibernateTransactionManager();
            transactionManager.setSessionFactory(sessionFactory().getObject());
            return transactionManager;
        }
    }

    private static AnnotationConfigApplicationContext context;
    private static ContactDao contacts;
    private static InteractionDao interactions;
    private static TransactionTemplate tx;

    @BeforeAll
    static void start() {
        context = new AnnotationConfigApplicationContext(H2Config.class);
        contacts = context.getBean(ContactDao.class);
        interactions = context.getBean(InteractionDao.class);
        tx = new TransactionTemplate(context.getBean(HibernateTransactionManager.class));
    }

    @AfterAll
    static void stop() {
        context.close();
    }

    @BeforeEach
    void clean() {
        SessionFactory factory = context.getBean(SessionFactory.class);
        tx.executeWithoutResult(status -> {
            factory.getCurrentSession().createQuery("delete from Interaction").executeUpdate();
            factory.getCurrentSession().createQuery("from Contact", Contact.class).list()
                    .forEach(c -> factory.getCurrentSession().delete(c));
        });
    }

    private static Contact save(String firstName, String organization, String... tags) {
        Contact contact = new Contact(firstName, null, null, null, organization);
        contact.setTags(new TreeSet<>(Arrays.asList(tags)));
        contacts.save(contact);
        return contact;
    }

    private static List<String> names(List<Contact> list) {
        return list.stream().map(Contact::getFirstName).collect(Collectors.toList());
    }

    @Test
    void savesAndFinds() {
        Contact anna = new Contact("Anna", null, "anna@example.com", null, "Clinic");
        contacts.save(anna);

        assertNotNull(anna.getId());
        assertEquals("Clinic", contacts.findById(anna.getId()).getOrganization());
        assertEquals(anna.getId(), contacts.findByEmail("ANNA@example.com").getId()); // case-insensitive
        assertNull(contacts.findByEmail("nobody@example.com"));
        assertNull(contacts.findById(999L));
    }

    @Test
    void searchesByTextAndTagSortedByName() {
        save("boris", "Garage");
        save("Anna", "Dental clinic", "doctor", "family");
        save("Clara", "Clinic of the eyes", "doctor");

        assertEquals(Arrays.asList("Anna", "boris", "Clara"), names(contacts.search(null, null)));
        assertEquals(Arrays.asList("Anna", "Clara"), names(contacts.search("clinic", null)));
        assertEquals(Arrays.asList("Anna", "Clara"), names(contacts.search(null, "doctor")));
        assertEquals(Arrays.asList("Anna"), names(contacts.search("dental", "doctor")));
        assertTrue(contacts.search(null, "unknown").isEmpty());
        assertEquals(Arrays.asList("doctor", "family"), contacts.findAllTags());
    }

    @Test
    void likeWildcardsAreLiteral() {
        save("Percent", "100%x");
        save("NoPercent", "100abcx");
        save("Underscore", "a_y");
        save("NoUnderscore", "azy");

        assertEquals(Arrays.asList("Percent"), names(contacts.search("100%x", null)));
        assertEquals(Arrays.asList("Underscore"), names(contacts.search("a_y", null)));
    }

    @Test
    void journalNewestFirstAndLastInteraction() {
        Contact anna = save("Anna", null);
        Interaction old = new Interaction(InteractionType.MEETING, LocalDate.of(2026, 1, 16), "First");
        old.setContact(anna);
        interactions.save(old);
        Interaction recent = new Interaction(InteractionType.CALL, LocalDate.of(2026, 12, 1), "Call");
        recent.setContact(anna);
        interactions.save(recent);

        List<Interaction> journal = interactions.findByContact(anna.getId());
        assertEquals(Arrays.asList("Call", "First"),
                journal.stream().map(Interaction::getNote).collect(Collectors.toList()));
        assertEquals(LocalDate.of(2026, 12, 1), contacts.findById(anna.getId()).getLastInteraction());

        assertNotNull(interactions.findByIdAndContact(recent.getId(), anna.getId()));
        Contact boris = save("Boris", null);
        assertNull(interactions.findByIdAndContact(recent.getId(), boris.getId())); // not his entry

        interactions.delete(interactions.findByIdAndContact(recent.getId(), anna.getId()));
        assertEquals(LocalDate.of(2026, 1, 16), contacts.findById(anna.getId()).getLastInteraction());
    }

    @Test
    void deletingAContactDeletesItsTagsAndJournal() {
        Contact anna = save("Anna", null, "doctor");
        Interaction call = new Interaction(InteractionType.CALL, LocalDate.of(2026, 12, 1), null);
        call.setContact(anna);
        interactions.save(call);

        tx.executeWithoutResult(s -> contacts.delete(contacts.findById(anna.getId())));

        assertNull(contacts.findById(anna.getId()));
        assertTrue(interactions.findByContact(anna.getId()).isEmpty());
        assertTrue(contacts.findAllTags().isEmpty());
    }
}
