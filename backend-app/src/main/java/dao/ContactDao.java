package dao;

import model.Contact;

import java.util.List;

/* Описание (2026): доступ к таблице contacts (реализация — ContactDaoImpl на Hibernate). */
public interface ContactDao {
    // Сохранить новый контакт
    void save(Contact contact);

    // Найти контакт по ID
    Contact findById(Long id);

    // 2026: to report a repeated email as 409 before the unique constraint of the table fails
    Contact findByEmail(String email);

    // 2026: the list with an optional text search (name, email, phone, organization, notes) and an optional tag;
    // null means "no filter". Sorted by name.
    List<Contact> search(String text, String tag);

    // 2026: all the tags in use, sorted - for the filter of the page
    List<String> findAllTags();

    // 2026: deletes the contact together with its tags and its journal
    void delete(Contact contact);
}
