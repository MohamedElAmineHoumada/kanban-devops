package com.kanban;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistoryRepository extends JpaRepository<ActionHistory, Long> {
    List<ActionHistory> findTop100ByOrderByIdDesc();
}
