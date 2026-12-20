package com.foodtruck.repository;

import com.foodtruck.entity.Order;
import com.foodtruck.entity.OrderStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.Collection;
import java.util.List;

@ApplicationScoped
public class OrderRepository {

    @PersistenceContext(unitName = "foodtruckPU")
    private EntityManager em;

    void setEntityManager(EntityManager em) {
        this.em = em;
    }

    public Order findById(Long id) {
        return em.createQuery(
                        "SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items "
                                + "WHERE o.id = :id",
                        Order.class)
                .setParameter("id", id)
                .getResultList().stream().findFirst().orElse(null);
    }

    public List<String> findAllPickupNumbers() {
        return em.createQuery("SELECT o.pickupNumber FROM Order o", String.class)
                .getResultList();
    }

    public Order findByPickupNumber(String pickupNumber) {
        return em.createQuery(
                        "SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items "
                                + "WHERE o.pickupNumber = :pickupNumber",
                        Order.class)
                .setParameter("pickupNumber", pickupNumber)
                .getResultList().stream().findFirst().orElse(null);
    }

    public List<Order> findByStatusesOldestFirst(Collection<OrderStatus> statuses) {
        return em.createQuery(
                        "SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items "
                                + "WHERE o.status IN :statuses "
                                + "ORDER BY o.createdAt ASC, o.id ASC",
                        Order.class)
                .setParameter("statuses", statuses)
                .getResultList();
    }

    public Order save(Order order) {
        if (order.getId() == null) {
            em.persist(order);
            return order;
        }
        return em.merge(order);
    }

    public void flush() {
        em.flush();
    }
}
