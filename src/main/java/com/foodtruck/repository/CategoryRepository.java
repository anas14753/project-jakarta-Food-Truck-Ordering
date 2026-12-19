package com.foodtruck.repository;

import com.foodtruck.entity.Category;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;

@ApplicationScoped
public class CategoryRepository {

    @PersistenceContext(unitName = "foodtruckPU")
    private EntityManager em;

    void setEntityManager(EntityManager em) {
        this.em = em;
    }

    public Category findById(Long id) {
        return em.find(Category.class, id);
    }

    public List<Category> findAllOrdered() {
        return em.createQuery(
                        "SELECT c FROM Category c ORDER BY c.displayOrder ASC, c.name ASC",
                        Category.class)
                .getResultList();
    }

    public List<Category> findAllWithItemsOrdered() {
        return em.createQuery(
                        "SELECT DISTINCT c FROM Category c LEFT JOIN FETCH c.items i "
                                + "ORDER BY c.displayOrder ASC, c.name ASC, i.name ASC",
                        Category.class)
                .getResultList();
    }

    public Category findByName(String name) {
        return em.createQuery(
                        "SELECT c FROM Category c WHERE c.name = :name",
                        Category.class)
                .setParameter("name", name)
                .getResultList().stream().findFirst().orElse(null);
    }

    public Category save(Category category) {
        if (category.getId() == null) {
            em.persist(category);
            return category;
        }
        return em.merge(category);
    }

    public void delete(Category category) {
        Category managed = em.contains(category) ? category : em.merge(category);
        em.remove(managed);
    }
}
