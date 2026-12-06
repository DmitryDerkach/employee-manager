package dao;

import model.Interaction;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/* Описание (2026): Журнал общения через Hibernate: HQL по полю связи (i.contact.id) — Hibernate сам переводит его
 * в колонку contact_id. */
@Repository
@Transactional
public class InteractionDaoImpl implements InteractionDao {

    @Autowired
    private SessionFactory sessionFactory;

    @Override
    public void save(Interaction interaction) {
        getCurrentSession().save(interaction);
    }

    @Override
    public Interaction findByIdAndContact(Long id, Long contactId) {
        return getCurrentSession()
                .createQuery("from Interaction i where i.id = :id and i.contact.id = :contactId", Interaction.class)
                .setParameter("id", id)
                .setParameter("contactId", contactId)
                .uniqueResult();
    }

    @Override
    public List<Interaction> findByContact(Long contactId) {
        return getCurrentSession()
                .createQuery("from Interaction i where i.contact.id = :contactId"
                        + " order by i.happenedOn desc, i.id desc", Interaction.class)
                .setParameter("contactId", contactId)
                .list();
    }

    @Override
    public void delete(Interaction interaction) {
        getCurrentSession().delete(interaction);
    }

    private Session getCurrentSession() {
        return sessionFactory.getCurrentSession();
    }
}
