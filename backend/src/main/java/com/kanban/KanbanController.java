package com.kanban;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class KanbanController {

    public record NameReq(String name) {}
    public record CardReq(String title, String description) {}
    public record MoveReq(Long columnId, int position) {}

    private final KanbanService service;

    @Value("${app.version}")
    private String version;

    /** Sert à la supervision (Nagios) et à rendre visible la bascule Blue-Green. */
    @GetMapping("/version")
    public Map<String, String> version() {
        return Map.of("version", version, "host", hostName());
    }

    @GetMapping("/boards")
    public List<Board> boards() { return service.boards(); }

    @PostMapping("/boards")
    public Board createBoard(@RequestBody NameReq r) { return service.createBoard(r.name()); }

    @GetMapping("/boards/{id}")
    public Board board(@PathVariable Long id) { return service.board(id); }

    @DeleteMapping("/boards/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBoard(@PathVariable Long id) { service.deleteBoard(id); }

    @PostMapping("/boards/{id}/columns")
    public KColumn addColumn(@PathVariable Long id, @RequestBody NameReq r) {
        return service.addColumn(id, r.name());
    }

    @DeleteMapping("/columns/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteColumn(@PathVariable Long id) { service.deleteColumn(id); }

    @PostMapping("/columns/{id}/cards")
    public Card addCard(@PathVariable Long id, @RequestBody CardReq r) {
        return service.addCard(id, r.title(), r.description());
    }

    @PutMapping("/cards/{id}/move")
    public Card move(@PathVariable Long id, @RequestBody MoveReq r) {
        return service.move(id, r.columnId(), r.position());
    }

    @DeleteMapping("/cards/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCard(@PathVariable Long id) { service.deleteCard(id); }

    @GetMapping("/history")
    public List<ActionHistory> history() { return service.history(); }

    @GetMapping("/export")
    public ResponseEntity<?> export(@RequestParam(defaultValue = "json") String format) {
        if ("csv".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=kanban-export.csv")
                    .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                    .body(service.exportCsv());
        }
        if ("json".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=kanban-export.json")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(service.boards());
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "format attendu : csv ou json");
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "inconnu";
        }
    }
}
