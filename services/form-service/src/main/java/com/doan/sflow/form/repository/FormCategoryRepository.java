package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.FormCategory;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FormCategoryRepository extends JpaRepository<FormCategory, Long> {

  boolean existsByCategoryCode(String categoryCode);

  Optional<FormCategory> findByCategoryCode(String categoryCode);

  long countByParentId(Long parentId);

  @Query("select count(f) from FormTemplate f where f.category.id = :categoryId")
  long countFormsByCategoryId(@Param("categoryId") Long categoryId);

  @Query(
      """
      select new map(
        c.id as id,
        c.categoryCode as categoryCode,
        c.name as name,
        c.name as categoryName,
        c.parent.id as parentId,
        c.sortOrder as sortOrder,
        c.sortOrder as orderIndex,
        (select count(f) from FormTemplate f where f.category.id = c.id) as formCount
      )
      from FormCategory c
      order by c.sortOrder, c.id
      """)
  List<Map<String, Object>> findCategoryRows();

  @Query(
      """
      select new map(
        c.id as id,
        c.categoryCode as categoryCode,
        c.name as name,
        c.name as categoryName,
        c.parent.id as parentId,
        c.sortOrder as sortOrder,
        c.sortOrder as orderIndex,
        c.level as level
      )
      from FormCategory c where c.id = :id
      """)
  Map<String, Object> findCategoryRow(@Param("id") Long id);
}
