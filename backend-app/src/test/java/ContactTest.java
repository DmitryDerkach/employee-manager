package model; // ⚠️ Должно совпадать с первой строкой в Contact.java

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/* Описание (2026): Первый модульный тест проекта (подключён ради покрытия в SonarCloud): геттеры и сеттеры
 * сущностей. С 2026 года — Contact и Interaction вместо Employee. */
public class ContactTest {

    @Test
    public void shouldCreateContactObject() {
        // 1. Arrange (Подготовка)
        Contact contact = new Contact();
        contact.setFirstName("Ivan");
        contact.setLastName("Ivanov");
        contact.setEmail("ivan@test.com");
        contact.setPhone("+375 29 111-22-33");
        contact.setOrganization("Clinic");
        contact.setNotes("Dentist");
        contact.setTags(new HashSet<>(Arrays.asList("doctor")));

        // 2. Act & Assert (Проверка)
        assertNotNull(contact);
        assertEquals("Ivan", contact.getFirstName());
        assertEquals("Ivanov", contact.getLastName());
        assertEquals("ivan@test.com", contact.getEmail());
        assertEquals("+375 29 111-22-33", contact.getPhone());
        assertEquals("Clinic", contact.getOrganization());
        assertEquals("Dentist", contact.getNotes());
        assertTrue(contact.getTags().contains("doctor"));
        assertTrue(contact.getInteractions().isEmpty());
    }

    @Test
    public void nullTagsBecomeAnEmptySet() {
        Contact contact = new Contact("Ivan", null, null, null, null);
        contact.setTags(null);
        assertNotNull(contact.getTags());
        assertTrue(contact.getTags().isEmpty());
    }

    @Test
    public void shouldCreateInteractionObject() {
        Contact contact = new Contact("Ivan", null, null, null, null);
        Interaction interaction = new Interaction(InteractionType.CALL, java.time.LocalDate.of(2026, 12, 6), "Hi");
        interaction.setId(7L);
        interaction.setContact(contact);

        assertEquals(7L, interaction.getId());
        assertEquals(InteractionType.CALL, interaction.getType());
        assertEquals(java.time.LocalDate.of(2026, 12, 6), interaction.getHappenedOn());
        assertEquals("Hi", interaction.getNote());
        assertEquals(contact, interaction.getContact());
    }
}
