package com.backbase.goldensample.review.listener;

import com.backbase.buildingblocks.backend.communication.event.EnvelopedEvent;
import com.backbase.buildingblocks.backend.communication.event.handler.EventHandler;
import com.backbase.goldensample.review.dto.ReviewDTO;
import com.backbase.goldensample.review.service.ReviewService;
import com.backbase.goldensample.review.service.ThirdPartyReviewAggregatorService;
import com.backbase.product.event.spec.v1.ProductCreatedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ProductCreateEventHandler implements EventHandler<ProductCreatedEvent> {

    private final ReviewService reviewService;
    private final ThirdPartyReviewAggregatorService thirdPartyReviewService;

    @Autowired
    public ProductCreateEventHandler(ReviewService reviewService,
        ThirdPartyReviewAggregatorService thirdPartyReviewService) {
        this.reviewService = reviewService;
        this.thirdPartyReviewService = thirdPartyReviewService;
    }

    @Override
    public void handle(EnvelopedEvent<ProductCreatedEvent> envelopedEvent) {
        ProductCreatedEvent event = envelopedEvent.getEvent();
        if (event == null || event.getProductId() == null) {
            log.error("Ignoring ProductCreatedEvent with missing payload or productId");
            return;
        }
        long productId;
        try {
            productId = Long.parseLong(event.getProductId());
        } catch (NumberFormatException ex) {
            log.error("Ignoring ProductCreatedEvent with invalid productId: '{}'", event.getProductId(), ex);
            return;
        }

        ReviewDTO dto = thirdPartyReviewService.getAverageReview(event.getName());
        dto.setProductId(productId);

        log.debug("productCreateEvent - received event with productId: {}", productId);

        reviewService.createReview(dto);
    }
}
