package service;

import model.Contact;
import model.Interaction;

import java.util.List;

/* Описание (2026): бизнес-логика личной CRM (слой между контроллером и DAO): проверяет и приводит в порядок данные
 * контакта перед сохранением, ведёт журнал общения и сообщает об ошибках исключениями из пакета exception. */
public interface ContactService {
    // returns the saved contact (with the id from the database) - POST answers 201 with it
    Contact createContact(Contact contact);

    // replaces the fields of the contact with the given ones (PUT); the journal stays
    Contact updateContact(Long id, Contact changes);

    void deleteContact(Long id);

    Contact getContactById(Long id);

    // text and tag are optional filters (null or blank - no filter)
    List<Contact> searchContacts(String text, String tag);

    List<String> getAllTags();

    Interaction addInteraction(Long contactId, Interaction interaction);

    List<Interaction> getInteractions(Long contactId);

    void deleteInteraction(Long contactId, Long interactionId);
}
