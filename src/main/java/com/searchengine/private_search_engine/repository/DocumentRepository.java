
package com.searchengine.private_search_engine.repository;

import com.searchengine.private_search_engine.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findByTitleContainingIgnoreCaseOrContentContainingIgnoreCase(
            String title,
            String content
    );

    @Query("""
       SELECT d FROM Document d
       WHERE LOWER(d.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
       OR LOWER(d.content) LIKE LOWER(CONCAT('%', :keyword, '%'))
       """)
    List<Document> searchByKeyword(@Param("keyword") String keyword);

    boolean existsByUrl(String url);
    Optional<Document> findByUrl(String url);
}
