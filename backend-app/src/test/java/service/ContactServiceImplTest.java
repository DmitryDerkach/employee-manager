package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dao.ContactDao;
import dao.InteractionDao;
import exception.DuplicateEmailException;
import exception.NotFoundException;
import exception.ValidationException;
import model.Contact;
import model.Interaction;
import model.InteractionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.stream.Collectors;

/* Описание (2026): модульные тесты бизнес-правил ContactServiceImpl — без Spring, Tomcat и базы: вместо Hibernate
 * DAO подставляются простые списки в памяти. (Бывший EmployeeServiceImplTest.) */
class ContactServiceImplTest {

    // a ContactDao that keeps the contacts in a list and gives ids like the database would
    private static final class InMemoryContactDao implements ContactDao {
        private final List<Contact> rows = new ArrayList<>();
        private long nextId = 1;

        @Override
        public void save(Contact contact) {
            contact.setId(nextId++);
            rows.add(contact);
        }

        @Override
        public Contact findById(Long id) {
            return rows.stream().filter(c -> c.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public Contact findByEmail(String email) {
            return rows.stream().filter(c -> email.equalsIgnoreCase(c.getEmail())).findFirst().orElse(null);
        }

        @Override
        public List<Contact> search(String text, String tag) {
            return rows.stream()
                    .filter(c -> text == null || (c.getFirstName() + " " + c.getOrganization())
                            .toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT)))
                    .filter(c -> tag == null || c.getTags().contains(tag))
                    .sorted(Comparator.comparing(Contact::getFirstName))
                    .collect(Collectors.toList());
        }

        @Override
        public List<String> findAllTags() {
            TreeSet<String> tags = new TreeSet<>();
            rows.forEach(c -> tags.addAll(c.getTags()));
            return new ArrayList<>(tags);
        }

        @Override
        public void delete(Contact contact) {
            rows.remove(contact);
        }
    }

    private static final class InMemoryInteractionDao implements InteractionDao {
        private final List<Interaction> rows = new ArrayList<>();
        private long nextId = 1;

        @Override
        public void save(Interaction interaction) {
            interaction.setId(nextId++);
            rows.add(interaction);
        }

        @Override
        public Interaction findByIdAndContact(Long id, Long contactId) {
            return rows.stream().filter(i -> i.getId().equals(id) && i.getContact().getId().equals(contactId))
                    .findFirst().orElse(null);
        }

        @Override
        public List<Interaction> findByContact(Long contactId) {
            return rows.stream().filter(i -> i.getContact().getId().equals(contactId)).collect(Collectors.toList());
        }

        @Override
        public void delete(Interaction interaction) {
            rows.remove(interaction);
        }
    }

    private InMemoryContactDao contacts;
    private InMemoryInteractionDao interactions;
    private ContactService service;

    @BeforeEach
    void setUp() {
        contacts = new InMemoryContactDao();
        interactions = new InMemoryInteractionDao();
        service = new ContactServiceImpl(contacts, interactions);
    }

    private static Contact valid(String email) {
        return new Contact("Ivan", "Ivanov", email, "+375 29 111-22-33", "Clinic");
    }

    // ---------------------------------------------------------------- create

    @Test
    void createsAValidContact() {
        Contact saved = service.createContact(valid("ivan@example.com"));
        assertNotNull(saved.getId());
        assertEquals(1, service.searchContacts(null, null).size());
        assertEquals("ivan@example.com", service.getContactById(saved.getId()).getEmail());
    }

    @Test
    void onlyTheFirstNameIsRequired() {
        Contact saved = service.createContact(new Contact("Mom", null, null, null, null));
        assertNotNull(saved.getId());
    }

    @Test
    void textIsTrimmedAndBlankBecomesNull() {
        Contact contact = new Contact("  Ivan  ", "   ", "  IVAN@Example.COM ", "", " Clinic ");
        contact.setNotes(" \n ");
        Contact saved = service.createContact(contact);
        assertEquals("Ivan", saved.getFirstName());
        assertNull(saved.getLastName());
        assertEquals("ivan@example.com", saved.getEmail()); // lowercased: Ivan@ and ivan@ are one address
        assertNull(saved.getPhone());
        assertEquals("Clinic", saved.getOrganization());
        assertNull(saved.getNotes());
    }

    @Test
    void tagsAreTrimmedLowercasedAndDeduplicated() {
        Contact contact = valid(null);
        contact.setTags(new HashSet<>(Arrays.asList(" Family ", "family", "", "  ", "Врач")));
        Contact saved = service.createContact(contact);
        assertEquals(new TreeSet<>(Arrays.asList("family", "врач")), saved.getTags());
    }

    @Test
    void missingFirstNameIsRejected() {
        assertEquals("firstName is required", assertThrows(ValidationException.class,
                () -> service.createContact(new Contact(" ", "Ivanov", null, null, null))).getMessage());
        assertThrows(ValidationException.class, () -> service.createContact(null));
        assertTrue(contacts.rows.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"plain", "no-at.example.com", "two@@example.com", "a@b", "with space@example.com"})
    void invalidEmailIsRejected(String email) {
        assertThrows(ValidationException.class, () -> service.createContact(valid(email)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"call me", "+", "()", "12345#"})
    void invalidPhoneIsRejected(String phone) {
        Contact contact = valid(null);
        contact.setPhone(phone);
        assertEquals("phone is not valid: " + phone,
                assertThrows(ValidationException.class, () -> service.createContact(contact)).getMessage());
    }

    @Test
    void tooLongFieldsAreRejected() {
        Contact contact = valid(null);
        contact.setFirstName(repeat('a', 101));
        assertEquals("firstName is longer than 100 characters",
                assertThrows(ValidationException.class, () -> service.createContact(contact)).getMessage());

        Contact tagged = valid(null);
        tagged.setTags(new HashSet<>(Arrays.asList(repeat('t', 51))));
        assertEquals("tag is longer than 50 characters",
                assertThrows(ValidationException.class, () -> service.createContact(tagged)).getMessage());
    }

    @Test
    void anIdFromTheClientIsRejected() {
        Contact contact = valid("id@example.com");
        contact.setId(42L);
        assertThrows(ValidationException.class, () -> service.createContact(contact));
    }

    @Test
    void repeatedEmailIsAConflictWhateverTheCase() {
        service.createContact(valid("dup@example.com"));
        assertThrows(DuplicateEmailException.class, () -> service.createContact(valid("DUP@example.com")));
        assertEquals(1, contacts.rows.size());
    }

    @Test
    void manyContactsWithoutAnEmailAreFine() {
        service.createContact(valid(null));
        service.createContact(valid(null));
        assertEquals(2, contacts.rows.size());
    }

    // ---------------------------------------------------------------- read, search

    @Test
    void unknownIdIsNotFound() {
        NotFoundException e = assertThrows(NotFoundException.class, () -> service.getContactById(999L));
        assertEquals("Contact with id 999 not found", e.getMessage());
    }

    @Test
    void searchPassesCleanFiltersToTheDao() {
        Contact anna = new Contact("Anna", null, null, null, "Dental clinic");
        anna.setTags(new HashSet<>(Arrays.asList("doctor")));
        service.createContact(anna);
        service.createContact(new Contact("Boris", null, null, null, "Garage"));

        assertEquals(2, service.searchContacts("  ", "").size());       // blank = no filter
        assertEquals("Anna", service.searchContacts(" dental ", null).get(0).getFirstName());
        assertEquals(1, service.searchContacts(null, " DOCTOR ").size()); // the tag is trimmed and lowercased
        assertEquals(Arrays.asList("doctor"), service.getAllTags());
    }

    // ---------------------------------------------------------------- update, delete

    @Test
    void updateReplacesTheFields() {
        Contact saved = service.createContact(valid("old@example.com"));
        saved.getTags().add("work");

        Contact changes = new Contact("Ivan", "Petrov", "new@example.com", null, null);
        changes.setTags(new HashSet<>(Arrays.asList("Family")));
        Contact updated = service.updateContact(saved.getId(), changes);

        assertEquals(saved.getId(), updated.getId());
        assertEquals("Petrov", updated.getLastName());
        assertEquals("new@example.com", updated.getEmail());
        assertNull(updated.getPhone());
        assertEquals(new TreeSet<>(Arrays.asList("family")), updated.getTags());
    }

    @Test
    void updateMayKeepItsOwnEmailButNotTakeAnother() {
        Contact ivan = service.createContact(valid("ivan@example.com"));
        service.createContact(valid("anna@example.com"));

        assertEquals("ivan@example.com", service.updateContact(ivan.getId(), valid("IVAN@example.com")).getEmail());
        assertThrows(DuplicateEmailException.class, () -> service.updateContact(ivan.getId(), valid("anna@example.com")));
    }

    @Test
    void updateChecksTheIdAndTheData() {
        Contact saved = service.createContact(valid(null));
        Contact other = valid(null);
        other.setId(saved.getId() + 1);
        assertThrows(ValidationException.class, () -> service.updateContact(saved.getId(), other));
        assertThrows(ValidationException.class, () -> service.updateContact(saved.getId(), new Contact()));
        assertThrows(ValidationException.class, () -> service.updateContact(saved.getId(), null));
        assertThrows(NotFoundException.class, () -> service.updateContact(999L, valid(null)));
        assertEquals("Ivanov", service.getContactById(saved.getId()).getLastName()); // nothing changed
    }

    @Test
    void deleteRemovesTheContact() {
        Contact saved = service.createContact(valid(null));
        service.deleteContact(saved.getId());
        assertTrue(contacts.rows.isEmpty());
        assertThrows(NotFoundException.class, () -> service.deleteContact(saved.getId()));
    }

    // ---------------------------------------------------------------- the journal

    @Test
    void addsAnInteraction() {
        Contact ivan = service.createContact(valid(null));
        Interaction saved = service.addInteraction(ivan.getId(),
                new Interaction(InteractionType.CALL, LocalDate.of(2026, 12, 1), "  Called back  "));

        assertNotNull(saved.getId());
        assertEquals(ivan, saved.getContact());
        assertEquals("Called back", saved.getNote());
        assertEquals(1, service.getInteractions(ivan.getId()).size());
    }

    @Test
    void theDateOfAnInteractionDefaultsToToday() {
        Contact ivan = service.createContact(valid(null));
        Interaction saved = service.addInteraction(ivan.getId(), new Interaction(InteractionType.MEETING, null, null));
        assertEquals(LocalDate.now(), saved.getHappenedOn());
    }

    @Test
    void anInteractionNeedsATypeAndAKnownContact() {
        Contact ivan = service.createContact(valid(null));
        assertEquals("type is required (CALL, MESSAGE, MEETING or OTHER)", assertThrows(ValidationException.class,
                () -> service.addInteraction(ivan.getId(), new Interaction(null, null, "x"))).getMessage());
        assertThrows(ValidationException.class, () -> service.addInteraction(ivan.getId(), null));

        Interaction withId = new Interaction(InteractionType.CALL, null, null);
        withId.setId(5L);
        assertThrows(ValidationException.class, () -> service.addInteraction(ivan.getId(), withId));

        Interaction longNote = new Interaction(InteractionType.CALL, null, repeat('n', 2001));
        assertThrows(ValidationException.class, () -> service.addInteraction(ivan.getId(), longNote));

        assertThrows(NotFoundException.class,
                () -> service.addInteraction(999L, new Interaction(InteractionType.CALL, null, null)));
        assertThrows(NotFoundException.class, () -> service.getInteractions(999L));
        assertTrue(interactions.rows.isEmpty());
    }

    @Test
    void anInteractionIsDeletedOnlyThroughItsOwnContact() {
        Contact ivan = service.createContact(valid(null));
        Contact anna = service.createContact(valid(null));
        Interaction call = service.addInteraction(ivan.getId(), new Interaction(InteractionType.CALL, null, null));

        NotFoundException e = assertThrows(NotFoundException.class,
                () -> service.deleteInteraction(anna.getId(), call.getId()));
        assertEquals("Interaction with id " + call.getId() + " of contact " + anna.getId() + " not found",
                e.getMessage());
        assertEquals(1, interactions.rows.size());

        service.deleteInteraction(ivan.getId(), call.getId());
        assertTrue(interactions.rows.isEmpty());
    }

    private static String repeat(char c, int times) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < times; i++) {
            text.append(c);
        }
        return text.toString();
    }
}
