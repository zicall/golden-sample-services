package com.backbase.goldensample.review.listener;

import com.backbase.buildingblocks.backend.communication.event.EnvelopedEvent;
import com.backbase.buildingblocks.backend.communication.event.handler.EventHandler;
import com.backbase.goldensample.review.service.ReviewService;
import com.backbase.product.event.spec.v1.ProductDeletedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ProductDeleteEventHandler implements EventHandler<ProductDeletedEvent> {

    private final ReviewService reviewService;

    @Autowired
    public ProductDeleteEventHandler(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @Override
    public void handle(EnvelopedEvent<ProductDeletedEvent> envelopedEvent) {
        ProductDeletedEvent event = envelopedEvent.getEvent();
        if (event == null || event.getProductId() == null) {
            log.error("Ignoring ProductDeletedEvent with missing payload or productId");
            return;
        }
        long productId;
        try {
            productId = Long.parseLong(event.getProductId());
        } catch (NumberFormatException ex) {
            log.error("Ignoring ProductDeletedEvent with invalid productId: '{}'", event.getProductId(), ex);
            return;
        }

        log.debug("productDeleteEvent - received event with productId: {}", productId);

        reviewService.deleteReviews(productId);
    }
}
