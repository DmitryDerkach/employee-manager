package dao;

import model.Interaction;

import java.util.List;

/* Описание (2026): доступ к журналу общения (таблица interactions; реализация — InteractionDaoImpl). */
public interface InteractionDao {
    void save(Interaction interaction);

    // the entry, only if it belongs to this contact (null otherwise)
    Interaction findByIdAndContact(Long id, Long contactId);

    // the journal of one contact, the newest first
    List<Interaction> findByContact(Long contactId);

    void delete(Interaction interaction);
}
