package com.kanban;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ColumnRepository extends JpaRepository<KColumn, Long> {
    long countByBoardId(Long boardId);
}
