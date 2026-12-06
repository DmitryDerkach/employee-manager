package com.example.api.tests;

import com.example.api.model.ContactDto;
import com.example.api.model.InteractionDto;
import config.TestConfig;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;

/* Описание (2026): API-тесты (TestNG + REST Assured) на запущенном приложении (бывший EmployeeApiTest): создание,
 * чтение, изменение, удаление, поиск и теги, журнал общения, выгрузка CSV и коды ошибок 400 / 404 / 409. */
public class ContactApiTest {

    @BeforeClass
    public void setUp() {
        // Настраиваем RestAssured: говорим ему, где живет наш сервер
        //RestAssured.baseURI = "http://localhost:8080";
        RestAssured.baseURI = TestConfig.BASE_URL;
    }

    // a value no other test (and no earlier run) has - the tests share one database
    private static String unique(String prefix) {
        return prefix + "_" + System.nanoTime();
    }

    private static ContactDto contact(String email) {
        return ContactDto.builder().firstName("Auto").lastName("Tester").organization("QA Lab")
                .phone("+375 29 000-00-00").email(email).build();
    }

    private static long create(ContactDto contact) {
        Integer id = given().contentType(ContentType.JSON).body(contact)
                .when().post("/contacts")
                .then().statusCode(201)
                .extract().path("id");
        return id.longValue();
    }

    @Test
    public void testCanCreateContact() {
        // --- 1. Подготовка данных (Arrange) ---
        // Генерируем уникальный email, чтобы при повторном запуске тест не падал из-за дубликата
        String uniqueEmail = unique("test") + "@example.com";

        // --- 2. Действие (Act) - Отправляем POST ---
        given() // "Дано":
                .contentType(ContentType.JSON) // Я отправляю JSON
                .body(contact(uniqueEmail))    // Вот тело запроса (Jackson сам превратит объект в JSON-строку)
                .when() // "Когда":
                .post("/contacts")             // Делаю POST на этот путь
                .then() // "Тогда":
                // fix 2026: the API answers 201 Created with the saved contact (it was 200 with an empty body)
                .statusCode(201)
                .header("Location", startsWith("/contacts/"))
                .body("id", notNullValue())
                .body("email", equalTo(uniqueEmail));

        // --- 3. Проверка (Assert) - Проверяем через GET ---
        List<ContactDto> contacts = given()
                .when()
                .get("/contacts")
                .then()
                .statusCode(200)
                .extract().body()
                // Магия RestAssured + Jackson: преврати JSON-ответ в список объектов ContactDto
                .jsonPath().getList(".", ContactDto.class);

        // Ищем наш контакт в списке по email
        boolean isFound = contacts.stream()
                .anyMatch(c -> uniqueEmail.equals(c.getEmail()));

        Assert.assertTrue(isFound, "Контакт с email " + uniqueEmail + " не был найден в списке!");
    }

    @Test
    public void testCannotCreateContactWithoutFirstName() {
        // 2026 (CRM): only the first name is required now (was: the email)
        ContactDto invalid = ContactDto.builder().lastName("Bugov").email(unique("noname") + "@example.com").build();

        given()
                .contentType(ContentType.JSON)
                .body(invalid)
                .when()
                .post("/contacts")
                .then()
                .log().all() // Эта команда выведет ответ сервера в консоль (чтобы мы увидели ошибку)
                // fix 2026: a missing field is the client's mistake -> 400 with an explanation (was 500)
                .statusCode(400)
                .body("message", equalTo("firstName is required"));
    }

    // ---------------------------------------------------------------- 2026: more cases

    @Test
    public void testAFirstNameAloneIsEnough() {
        given().contentType(ContentType.JSON).body("{\"firstName\": \"  Mom  \", \"email\": \"\"}")
                .when().post("/contacts")
                .then().statusCode(201)
                .body("firstName", equalTo("Mom"))   // trimmed
                .body("email", equalTo(null));       // "" -> null: many contacts may have no email
    }

    @Test
    public void testCanGetContactById() {
        String email = unique("by_id") + "@example.com";
        long id = create(contact(email));

        ContactDto found = given().when().get("/contacts/" + id)
                .then().statusCode(200)
                .extract().as(ContactDto.class);
        Assert.assertEquals(found.getEmail(), email);
        Assert.assertEquals(found.getId(), Long.valueOf(id));
    }

    @Test
    public void testUnknownIdIsNotFound() {
        // was 200 with an empty body
        given().when().get("/contacts/999999999")
                .then().statusCode(404)
                .body("status", equalTo(404))
                .body("message", equalTo("Contact with id 999999999 not found"));
    }

    @Test
    public void testANonNumericIdIsABadRequest() {
        given().when().get("/contacts/abc")
                .then().statusCode(400)
                .body("message", equalTo("id is not valid: abc"));
    }

    @Test
    public void testRepeatedEmailIsAConflict() {
        // was 500 from the unique constraint of the table
        String email = unique("dup") + "@example.com";
        create(contact(email));
        given().contentType(ContentType.JSON).body(contact(email.toUpperCase())).when().post("/contacts")
                .then().statusCode(409)
                .body("message", containsString(email));
    }

    @Test
    public void testInvalidEmailAndPhoneAreRejected() {
        given().contentType(ContentType.JSON).body(contact("not-an-email")).when().post("/contacts")
                .then().statusCode(400)
                .body("message", startsWith("email is not valid"));

        ContactDto badPhone = contact(null);
        badPhone.setPhone("call me");
        given().contentType(ContentType.JSON).body(badPhone).when().post("/contacts")
                .then().statusCode(400)
                .body("message", equalTo("phone is not valid: call me"));
    }

    @Test
    public void testBrokenJsonIsABadRequest() {
        given().contentType(ContentType.JSON).body("{\"firstName\": \"A\", \"tags\": ")
                .when().post("/contacts")
                .then().statusCode(400);
    }

    @Test
    public void testCanUpdateContact() {
        long id = create(contact(unique("upd") + "@example.com"));
        String newEmail = unique("new") + "@example.com";
        ContactDto changes = ContactDto.builder().firstName("Changed").email(newEmail)
                .tags(Arrays.asList("Work", " work ")).notes("line 1\nline 2").build();

        given().contentType(ContentType.JSON).body(changes).when().put("/contacts/" + id)
                .then().statusCode(200)
                .body("id", equalTo((int) id))
                .body("firstName", equalTo("Changed"))
                .body("lastName", equalTo(null))      // PUT replaces every field
                .body("tags", equalTo(Arrays.asList("work")));

        ContactDto stored = given().when().get("/contacts/" + id).then().statusCode(200)
                .extract().as(ContactDto.class);
        Assert.assertEquals(stored.getEmail(), newEmail);
        Assert.assertEquals(stored.getNotes(), "line 1\nline 2");
    }

    @Test
    public void testUpdateErrors() {
        String taken = unique("taken") + "@example.com";
        create(contact(taken));
        long id = create(contact(null));

        given().contentType(ContentType.JSON).body(contact(taken)).when().put("/contacts/" + id)
                .then().statusCode(409);
        given().contentType(ContentType.JSON).body(ContactDto.builder().lastName("x").build())
                .when().put("/contacts/" + id)
                .then().statusCode(400);
        given().contentType(ContentType.JSON).body(contact(null)).when().put("/contacts/999999999")
                .then().statusCode(404);
    }

    @Test
    public void testCanDeleteContactWithItsJournal() {
        long id = create(contact(null));
        addInteraction(id, InteractionDto.builder().type("CALL").build());

        given().when().delete("/contacts/" + id).then().statusCode(204);
        given().when().get("/contacts/" + id).then().statusCode(404);
        given().when().get("/contacts/" + id + "/interactions").then().statusCode(404);
        given().when().delete("/contacts/" + id).then().statusCode(404);
    }

    @Test
    public void testSearchAndTagFilter() {
        String org = unique("Clinic");
        String tag = unique("tag").toLowerCase();
        ContactDto anna = ContactDto.builder().firstName("Anna").organization(org).tags(Arrays.asList(tag)).build();
        ContactDto boris = ContactDto.builder().firstName("Boris").organization(org).build();
        create(boris);
        create(anna);

        // by a part of the organization, any case; sorted by name
        given().queryParam("q", org.toUpperCase().substring(2)).when().get("/contacts")
                .then().statusCode(200)
                .body("$", hasSize(2))
                .body("[0].firstName", equalTo("Anna"))
                .body("[1].firstName", equalTo("Boris"));
        // by the tag (the filter is case-insensitive too)
        given().queryParam("tag", tag.toUpperCase()).when().get("/contacts")
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].firstName", equalTo("Anna"));
        // both
        given().queryParam("q", "boris").queryParam("tag", tag).when().get("/contacts")
                .then().statusCode(200)
                .body("$", hasSize(0));
        // the tag is in the list of all tags
        List<String> tags = given().when().get("/contacts/tags").then().statusCode(200)
                .extract().jsonPath().getList(".", String.class);
        Assert.assertTrue(tags.contains(tag), tags.toString());
    }

    @Test
    public void testLikeWildcardsAreLiteral() {
        // "%" and "_" typed by the user are characters, not LIKE wildcards. Each pair differs only where the
        // wildcard would match: if they were not escaped, the search would find both contacts of the pair.
        String token = unique("wild");
        create(ContactDto.builder().firstName("Percent").organization(token + " 100%x").build());
        create(ContactDto.builder().firstName("NoPercent").organization(token + " 100abcx").build());
        create(ContactDto.builder().firstName("Underscore").organization(token + " a_y").build());
        create(ContactDto.builder().firstName("NoUnderscore").organization(token + " azy").build());

        given().queryParam("q", token + " 100%x").when().get("/contacts")
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].firstName", equalTo("Percent"));
        given().queryParam("q", token + " a_y").when().get("/contacts")
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].firstName", equalTo("Underscore"));
    }

    // ---------------------------------------------------------------- 2026: the journal

    private static InteractionDto addInteraction(long contactId, InteractionDto interaction) {
        return given().contentType(ContentType.JSON).body(interaction)
                .when().post("/contacts/" + contactId + "/interactions")
                .then().statusCode(201)
                .header("Location", startsWith("/contacts/" + contactId + "/interactions/"))
                .extract().as(InteractionDto.class);
    }

    @Test
    public void testJournalOfAContact() {
        long id = create(contact(null));
        InteractionDto old = addInteraction(id,
                InteractionDto.builder().type("MEETING").happenedOn("2026-01-16").note("First meeting").build());
        InteractionDto today = addInteraction(id, InteractionDto.builder().type("CALL").build());
        Assert.assertEquals(today.getHappenedOn(), LocalDate.now().toString(), "the date defaults to today");

        // newest first
        List<InteractionDto> journal = given().when().get("/contacts/" + id + "/interactions")
                .then().statusCode(200)
                .extract().jsonPath().getList(".", InteractionDto.class);
        Assert.assertEquals(journal.size(), 2);
        Assert.assertEquals(journal.get(0).getId(), today.getId());
        Assert.assertEquals(journal.get(1).getNote(), "First meeting");

        // the contact shows the date of the latest entry
        given().when().get("/contacts/" + id).then().statusCode(200)
                .body("lastInteraction", equalTo(LocalDate.now().toString()));

        given().when().delete("/contacts/" + id + "/interactions/" + today.getId()).then().statusCode(204);
        given().when().get("/contacts/" + id).then().statusCode(200)
                .body("lastInteraction", equalTo("2026-01-16"));
        Assert.assertNotNull(old.getId());
    }

    @Test
    public void testJournalErrors() {
        long id = create(contact(null));
        long other = create(contact(null));
        InteractionDto call = addInteraction(id, InteractionDto.builder().type("CALL").build());

        given().contentType(ContentType.JSON).body("{\"note\": \"no type\"}")
                .when().post("/contacts/" + id + "/interactions")
                .then().statusCode(400)
                .body("message", startsWith("type is required"));
        given().contentType(ContentType.JSON).body("{\"type\": \"LETTER\"}")
                .when().post("/contacts/" + id + "/interactions")
                .then().statusCode(400);
        given().contentType(ContentType.JSON).body("{\"type\": \"CALL\", \"happenedOn\": \"yesterday\"}")
                .when().post("/contacts/" + id + "/interactions")
                .then().statusCode(400);
        given().contentType(ContentType.JSON).body("{\"type\": \"CALL\"}")
                .when().post("/contacts/999999999/interactions")
                .then().statusCode(404);
        // an entry is deleted only through its own contact
        given().when().delete("/contacts/" + other + "/interactions/" + call.getId())
                .then().statusCode(404);
    }

    @Test
    public void testCsvExport() {
        String name = unique("Csv");
        create(ContactDto.builder().firstName(name).notes("=1+1").build());

        String csv = given().when().get("/contacts/export.csv")
                .then().statusCode(200)
                .contentType(startsWith("text/csv"))
                .header("Content-Disposition", startsWith("attachment; filename=\"contacts-"))
                .extract().asString();
        Assert.assertTrue(csv.contains("id,firstName,lastName,email,phone,organization,tags,lastInteraction,notes"));
        // the formula from the notes is written as text ('=1+1), not as =1+1
        Assert.assertTrue(csv.contains("," + name + ",") && csv.contains(",'=1+1"), csv);
    }
}
