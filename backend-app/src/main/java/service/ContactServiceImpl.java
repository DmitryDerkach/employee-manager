package service;

import dao.ContactDao;
import dao.InteractionDao;
import exception.DuplicateEmailException;
import exception.NotFoundException;
import exception.ValidationException;
import model.Contact;
import model.Interaction;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/* Описание (2026): правила личной CRM: обязательное имя, необязательные, но правильные email и телефон, email без
 * повторов, теги в нижнем регистре, длины полей как у колонок таблицы; журнал — только у существующего контакта. */
// @Service — говорит Спрингу: "Это класс бизнес-логики. Создай его бин".
// Это аналог @Repository, только для другого слоя.
@Service
@Transactional // Транзакции лучше управлять на уровне Сервиса!
public class ContactServiceImpl implements ContactService {

    // a simple shape check (something@something.something); the browser form checks the same with type="email"
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    // digits, spaces and + ( ) - . ; at least one digit is checked separately
    private static final Pattern PHONE = Pattern.compile("^[0-9+()\\-.\\s]+$");

    // Сервис "нанимает" DAO для грязной работы с базой
    private final ContactDao contactDao;
    private final InteractionDao interactionDao;

    // constructor injection - the unit test passes its own in-memory DAOs without Spring
    @Autowired
    public ContactServiceImpl(ContactDao contactDao, InteractionDao interactionDao) {
        this.contactDao = contactDao;
        this.interactionDao = interactionDao;
    }

    @Override
    public Contact createContact(Contact contact) {
        if (contact == null) {
            throw new ValidationException("Contact is required");
        }
        if (contact.getId() != null) {
            throw new ValidationException("id is assigned by the database, do not send it");
        }
        normalizeAndValidate(contact);
        checkEmailIsFree(contact.getEmail(), null);

        // Если всё ок — поручаем DAO сохранить
        contactDao.save(contact);
        return contact;
    }

    @Override
    public Contact updateContact(Long id, Contact changes) {
        if (changes == null) {
            throw new ValidationException("Contact is required");
        }
        if (changes.getId() != null && !changes.getId().equals(id)) {
            throw new ValidationException("id in the body (" + changes.getId()
                    + ") differs from the address (" + id + ")");
        }
        Contact contact = getContactById(id);
        normalizeAndValidate(changes);
        checkEmailIsFree(changes.getEmail(), id);

        // the contact is attached to the Hibernate session of this transaction: the changed fields are written to the
        // database on commit (dirty checking), no explicit "update" call is needed
        contact.setFirstName(changes.getFirstName());
        contact.setLastName(changes.getLastName());
        contact.setEmail(changes.getEmail());
        contact.setPhone(changes.getPhone());
        contact.setOrganization(changes.getOrganization());
        contact.setNotes(changes.getNotes());
        contact.getTags().clear();
        contact.getTags().addAll(changes.getTags());
        return contact;
    }

    @Override
    public void deleteContact(Long id) {
        contactDao.delete(getContactById(id));
    }

    @Override
    public Contact getContactById(Long id) {
        Contact contact = contactDao.findById(id);
        if (contact == null) {
            throw new NotFoundException("Contact with id " + id + " not found");
        }
        return contact;
    }

    @Override
    public List<Contact> searchContacts(String text, String tag) {
        String cleanText = trimToNull(text);
        String cleanTag = trimToNull(tag);
        return contactDao.search(cleanText, cleanTag == null ? null : cleanTag.toLowerCase(Locale.ROOT));
    }

    @Override
    public List<String> getAllTags() {
        return contactDao.findAllTags();
    }

    @Override
    public Interaction addInteraction(Long contactId, Interaction interaction) {
        Contact contact = getContactById(contactId);
        if (interaction == null) {
            throw new ValidationException("Interaction is required");
        }
        if (interaction.getId() != null) {
            throw new ValidationException("id is assigned by the database, do not send it");
        }
        if (interaction.getType() == null) {
            throw new ValidationException("type is required (CALL, MESSAGE, MEETING or OTHER)");
        }
        if (interaction.getHappenedOn() == null) {
            interaction.setHappenedOn(LocalDate.now());
        }
        interaction.setNote(trimToNull(interaction.getNote()));
        checkLength("note", interaction.getNote(), 2000);

        interaction.setContact(contact);
        interactionDao.save(interaction);
        return interaction;
    }

    @Override
    public List<Interaction> getInteractions(Long contactId) {
        getContactById(contactId); // 404 for an unknown contact, not an empty list
        return interactionDao.findByContact(contactId);
    }

    @Override
    public void deleteInteraction(Long contactId, Long interactionId) {
        getContactById(contactId);
        Interaction interaction = interactionDao.findByIdAndContact(interactionId, contactId);
        if (interaction == null) {
            throw new NotFoundException("Interaction with id " + interactionId + " of contact " + contactId
                    + " not found");
        }
        interactionDao.delete(interaction);
    }

    // trims every text field, turns "" into null, lowercases the email and the tags; then the same rules as the
    // columns of the table (first_name NOT NULL, the lengths) plus a sane email and phone
    private void normalizeAndValidate(Contact contact) {
        contact.setFirstName(trimToNull(contact.getFirstName()));
        contact.setLastName(trimToNull(contact.getLastName()));
        String email = trimToNull(contact.getEmail());
        contact.setEmail(email == null ? null : email.toLowerCase(Locale.ROOT));
        contact.setPhone(trimToNull(contact.getPhone()));
        contact.setOrganization(trimToNull(contact.getOrganization()));
        contact.setNotes(trimToNull(contact.getNotes()));
        contact.setTags(normalizeTags(contact.getTags()));

        if (contact.getFirstName() == null) {
            throw new ValidationException("firstName is required");
        }
        checkLength("firstName", contact.getFirstName(), 100);
        checkLength("lastName", contact.getLastName(), 100);
        checkLength("email", contact.getEmail(), 255);
        checkLength("phone", contact.getPhone(), 30);
        checkLength("organization", contact.getOrganization(), 255);
        checkLength("notes", contact.getNotes(), 4000);
        if (contact.getEmail() != null && !EMAIL.matcher(contact.getEmail()).matches()) {
            throw new ValidationException("email is not valid: " + contact.getEmail());
        }
        if (contact.getPhone() != null
                && (!PHONE.matcher(contact.getPhone()).matches() || !contact.getPhone().matches(".*\\d.*"))) {
            throw new ValidationException("phone is not valid: " + contact.getPhone());
        }
    }

    private static Set<String> normalizeTags(Set<String> tags) {
        Set<String> clean = new TreeSet<>();
        if (tags == null) {
            return clean;
        }
        for (String tag : tags) {
            String value = trimToNull(tag);
            if (value != null) {
                checkLength("tag", value, 50);
                clean.add(value.toLowerCase(Locale.ROOT));
            }
        }
        return clean;
    }

    // ownId - the contact being updated (it may keep its own email); null when creating
    private void checkEmailIsFree(String email, Long ownId) {
        if (email == null) {
            return;
        }
        Contact owner = contactDao.findByEmail(email);
        if (owner != null && !owner.getId().equals(ownId)) {
            throw new DuplicateEmailException(email);
        }
    }

    private static void checkLength(String field, String value, int max) {
        if (value != null && value.length() > max) {
            throw new ValidationException(field + " is longer than " + max + " characters");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
