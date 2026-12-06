package dao;

import model.Contact;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.query.Query;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/* Описание (2026): Доступ к таблице contacts через Hibernate Session и HQL. */
// @Repository — говорит Спрингу: "Это класс для работы с БД. Создай его бин".
@Repository
// @Transactional — говорит: "Все методы этого класса должны выполняться в транзакции".
// (Открыть транзакцию -> Сделать дело -> Закоммитить). Без этого Hibernate ругается.
@Transactional
public class ContactDaoImpl implements ContactDao {

    // Внедряем ту самую Фабрику, которую настраивали в HibernateConfig
    @Autowired
    private SessionFactory sessionFactory;

    @Override
    public void save(Contact contact) {
        // Получаем текущую сессию (соединение) и сохраняем объект
        getCurrentSession().save(contact);
    }

    @Override
    public Contact findById(Long id) {
        return getCurrentSession().get(Contact.class, id);
    }

    // 2026: HQL with a parameter (never concatenate user input into a query)
    @Override
    public Contact findByEmail(String email) {
        return getCurrentSession()
                .createQuery("from Contact where lower(email) = :email", Contact.class)
                .setParameter("email", email.toLowerCase(Locale.ROOT))
                .uniqueResult();
    }

    // Здесь используется HQL (Hibernate Query Language)
    // Мы пишем не "SELECT * FROM contacts", а "FROM Contact" (имя Класса, а не таблицы!)
    // 2026: the query is put together from fixed pieces; the user's text goes only into parameters.
    // "member of" checks the tag in contact_tags with a subquery - no join, so no duplicate rows.
    @Override
    public List<Contact> search(String text, String tag) {
        StringBuilder hql = new StringBuilder("from Contact c where 1 = 1");
        if (text != null) {
            hql.append(" and (lower(c.firstName) like :text or lower(c.lastName) like :text")
                    .append(" or lower(c.email) like :text or lower(c.phone) like :text")
                    .append(" or lower(c.organization) like :text or lower(c.notes) like :text)");
        }
        if (tag != null) {
            hql.append(" and :tag member of c.tags");
        }
        hql.append(" order by lower(c.firstName), lower(c.lastName), c.id");

        Query<Contact> query = getCurrentSession().createQuery(hql.toString(), Contact.class);
        if (text != null) {
            query.setParameter("text", "%" + escapeLike(text.toLowerCase(Locale.ROOT)) + "%");
        }
        if (tag != null) {
            query.setParameter("tag", tag);
        }
        return query.list();
    }

    @Override
    public List<String> findAllTags() {
        return getCurrentSession()
                .createQuery("select distinct t from Contact c join c.tags t order by t", String.class)
                .list();
    }

    @Override
    public void delete(Contact contact) {
        getCurrentSession().delete(contact);
    }

    // "%" and "_" typed by the user are literal characters, not LIKE wildcards (PostgreSQL's default escape is \)
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    // Вспомогательный метод, чтобы код был чище
    private Session getCurrentSession() {
        return sessionFactory.getCurrentSession();
    }
}
