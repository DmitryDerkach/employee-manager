package testsupport;

import dao.InteractionDao;
import model.Interaction;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/* Описание (2026): InteractionDao для модульных тестов — записи журнала в списке, без Hibernate. */
public final class InMemoryInteractionDao implements InteractionDao {

    public final List<Interaction> rows = new ArrayList<>();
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
