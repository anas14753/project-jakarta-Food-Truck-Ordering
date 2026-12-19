package com.foodtruck.repository;

import com.foodtruck.entity.MenuItem;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;

@ApplicationScoped
public class MenuItemRepository {

    @PersistenceContext(unitName = "foodtruckPU")
    private EntityManager em;

    void setEntityManager(EntityManager em) {
        this.em = em;
    }

    public MenuItem findById(Long id) {
        return em.find(MenuItem.class, id);
    }

    public List<MenuItem> findAllWithCategory() {
        return em.createQuery(
                        "SELECT m FROM MenuItem m JOIN FETCH m.category ORDER BY m.name ASC",
                        MenuItem.class)
                .getResultList();
    }

    public List<MenuItem> findByCategoryId(Long categoryId) {
        return em.createQuery(
                        "SELECT m FROM MenuItem m WHERE m.category.id = :categoryId ORDER BY m.name ASC",
                        MenuItem.class)
                .setParameter("categoryId", categoryId)
                .getResultList();
    }

    public List<MenuItem> findAvailable() {
        return em.createQuery(
                        "SELECT m FROM MenuItem m WHERE m.available = true ORDER BY m.name ASC",
                        MenuItem.class)
                .getResultList();
    }

    public MenuItem save(MenuItem menuItem) {
        if (menuItem.getId() == null) {
            em.persist(menuItem);
            return menuItem;
        }
        return em.merge(menuItem);
    }

    public long countOrderReferences(Long menuItemId) {
        return em.createQuery(
                        "SELECT COUNT(oi) FROM OrderItem oi WHERE oi.menuItem.id = :menuItemId",
                        Long.class)
                .setParameter("menuItemId", menuItemId)
                .getSingleResult();
    }

    public void delete(MenuItem menuItem) {
        MenuItem managed = em.contains(menuItem) ? menuItem : em.merge(menuItem);
        em.remove(managed);
    }
}
