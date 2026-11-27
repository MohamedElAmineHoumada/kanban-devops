package com.kanban;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class KanbanService {

    private final BoardRepository boards;
    private final ColumnRepository columns;
    private final CardRepository cards;
    private final HistoryRepository history;

    // ---------- lecture ----------
    @Transactional(readOnly = true)
    public List<Board> boards() {
        return boards.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Board board(Long id) {
        return boards.findById(id).orElseThrow(KanbanService::notFound);
    }

    @Transactional(readOnly = true)
    public List<ActionHistory> history() {
        return history.findTop100ByOrderByIdDesc();
    }

    // ---------- tableaux ----------
    public Board createBoard(String name) {
        Board b = new Board();
        b.setName(required(name));
        b = boards.save(b);
        log("CREATE", "BOARD", b.getId(), "Tableau « " + b.getName() + " » créé");
        return b;
    }

    public void deleteBoard(Long id) {
        Board b = board(id);
        String name = b.getName();
        boards.delete(b);
        log("DELETE", "BOARD", id, "Tableau « " + name + " » supprimé");
    }

    // ---------- colonnes ----------
    public KColumn addColumn(Long boardId, String name) {
        Board b = board(boardId);
        KColumn c = new KColumn();
        c.setName(required(name));
        c.setBoard(b);
        c.setPos((int) columns.countByBoardId(boardId));
        c = columns.save(c);
        log("CREATE", "COLUMN", c.getId(), "Colonne « " + c.getName() + " » ajoutée à « " + b.getName() + " »");
        return c;
    }

    public void deleteColumn(Long id) {
        KColumn c = columns.findById(id).orElseThrow(KanbanService::notFound);
        String name = c.getName();
        columns.delete(c);
        log("DELETE", "COLUMN", id, "Colonne « " + name + " » supprimée");
    }

    // ---------- cartes ----------
    public Card addCard(Long columnId, String title, String description) {
        KColumn col = columns.findById(columnId).orElseThrow(KanbanService::notFound);
        Card k = new Card();
        k.setTitle(required(title));
        k.setDescription(description == null ? "" : description.trim());
        k.setColumn(col);
        k.setPos((int) cards.countByColumnId(columnId));
        k = cards.save(k);
        log("CREATE", "CARD", k.getId(), "Carte « " + k.getTitle() + " » créée dans « " + col.getName() + " »");
        return k;
    }

    public void deleteCard(Long id) {
        Card k = cards.findById(id).orElseThrow(KanbanService::notFound);
        Long colId = k.getColumn().getId();
        String title = k.getTitle();
        cards.delete(k);
        renumber(cards.findByColumnIdOrderByPosAsc(colId));
        log("DELETE", "CARD", id, "Carte « " + title + " » supprimée");
    }

    public Card move(Long cardId, Long toColumnId, int position) {
        Card card = cards.findById(cardId).orElseThrow(KanbanService::notFound);
        KColumn to = columns.findById(toColumnId).orElseThrow(KanbanService::notFound);
        KColumn from = card.getColumn();
        Long fromId = from.getId();
        String fromName = from.getName();

        card.setColumn(to);
        List<Card> target = new ArrayList<>(cards.findByColumnIdOrderByPosAsc(toColumnId));
        target.removeIf(c -> c.getId().equals(cardId));
        target.add(Math.max(0, Math.min(position, target.size())), card);
        renumber(target);
        if (!fromId.equals(toColumnId)) {
            renumber(cards.findByColumnIdOrderByPosAsc(fromId));
        }

        String details = fromId.equals(toColumnId)
                ? "Carte « " + card.getTitle() + " » réordonnée dans « " + to.getName() + " »"
                : "Carte « " + card.getTitle() + " » : " + fromName + " → " + to.getName();
        log("MOVE", "CARD", cardId, details);
        return card;
    }

    // ---------- export ----------
    @Transactional(readOnly = true)
    public String exportCsv() {
        StringBuilder sb = new StringBuilder("board,column,card,description,position\n");
        for (Board b : boards.findAll(Sort.by("id"))) {
            for (KColumn c : b.getColumns()) {
                for (Card k : c.getCards()) {
                    sb.append(csv(b.getName())).append(',')
                      .append(csv(c.getName())).append(',')
                      .append(csv(k.getTitle())).append(',')
                      .append(csv(k.getDescription())).append(',')
                      .append(k.getPos()).append('\n');
                }
            }
        }
        return sb.toString();
    }

    // ---------- utilitaires ----------
    private void log(String action, String entity, Long entityId, String details) {
        ActionHistory h = new ActionHistory();
        h.setAction(action);
        h.setEntity(entity);
        h.setEntityId(entityId);
        h.setDetails(details);
        history.save(h);
    }

    private static void renumber(List<Card> list) {
        for (int i = 0; i < list.size(); i++) {
            list.get(i).setPos(i);
        }
    }

    private static String csv(String s) {
        return s == null ? "" : "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static String required(String s) {
        if (s == null || s.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valeur obligatoire");
        }
        return s.trim();
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
