package testsupport;

import dao.ContactDao;
import model.Contact;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.stream.Collectors;

/* Описание (2026): ContactDao для модульных тестов — контакты в списке, id выдаются как в базе. Без Hibernate и
 * PostgreSQL; поиск упрощён (имя и организация), этого хватает для проверки сервиса и контроллера. */
public final class InMemoryContactDao implements ContactDao {

    public final List<Contact> rows = new ArrayList<>();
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
