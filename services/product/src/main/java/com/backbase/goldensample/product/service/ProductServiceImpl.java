package com.backbase.goldensample.product.service;

import com.backbase.buildingblocks.backend.communication.event.EnvelopedEvent;
import com.backbase.buildingblocks.backend.communication.event.proxy.EventBus;
import com.backbase.buildingblocks.presentation.errors.NotFoundException;
import com.backbase.goldensample.product.mapper.ProductMapper;
import com.backbase.goldensample.product.persistence.ProductEntity;
import com.backbase.goldensample.product.persistence.ProductRepository;
import com.backbase.product.api.service.v1.model.Product;
import com.backbase.product.api.service.v1.model.ProductId;
import com.backbase.product.event.spec.v1.ProductCreatedEvent;
import com.backbase.product.event.spec.v1.ProductDeletedEvent;
import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Slf4j
@AllArgsConstructor
@Transactional
public class ProductServiceImpl implements ProductService {

    private final ProductMapper mapper;
    private final ProductRepository repository;
    private final EventBus eventBus;

    @Override
    public ProductId createProduct(Product body) {
        ProductEntity entity = mapper.apiToEntity(body);
        log.debug("Service creating product {}", entity);
        ProductEntity entityWithId = repository.save(entity);
        ProductId productId = new ProductId();
        productId.setId(entityWithId.getId());

        emitCreatedEvent(entityWithId);

        return productId;
    }

    @Override
    public void updateProduct(Product body) {
        if (body.getProductId() == null || !repository.existsById(body.getProductId())) {
            throw new NotFoundException(String.format("Item is not found with id : '%s'", body.getProductId()));
        }
        ProductEntity entity = mapper.apiToEntity(body);
        log.debug("Service updating product {}", entity);
        repository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductEntity getProduct(long productId) {
        log.debug("Get the Product with Id {}", productId);
        return repository.findById(productId)
            .orElseThrow(() -> new NotFoundException(String.format("Item is not found with id : '%s'", productId)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductEntity> getAllProducts() {
        List<ProductEntity> productEntityList = repository.findAll();
        log.debug("Get all the Products, total: {}", productEntityList.size());
        return productEntityList;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductEntity> getAllProducts(Pageable pageable) {
        Page<ProductEntity> productPage = repository.findAll(pageable);
        log.debug("Get page {} of Products, size: {}", pageable.getPageNumber(), productPage.getNumberOfElements());
        return productPage;
    }

    /*
     Implementation is idempotent, that is,
     it will not report any failure if the entity is not found Always 200
    */
    @Override
    public void deleteProduct(long productId) {

        log.debug("deleteProduct: tries to delete an entity with productId: {}", productId);

        repository.findById(productId).ifPresent(productEntity -> {
            repository.delete(productEntity);
            emitDeletedEvent(productEntity);
        });
    }

    /**
     * Create product created event and add it to the queue after transaction commit.
     *
     * @param productEntity product
     */
    private void emitCreatedEvent(ProductEntity productEntity) {
        ProductCreatedEvent event = mapper.entityToCreatedEvent(productEntity);
        EnvelopedEvent<ProductCreatedEvent> envelopedEvent = new EnvelopedEvent<>();
        envelopedEvent.setEvent(event);
        runAfterCommit(() -> eventBus.emitEvent(envelopedEvent));
    }

    /**
     * Create product deleted event and add it to the queue after transaction commit.
     *
     * @param productEntity product
     */
    private void emitDeletedEvent(ProductEntity productEntity) {
        ProductDeletedEvent event = mapper.entityToDeletedEvent(productEntity);
        event.setDeleteDate(LocalDate.now());
        EnvelopedEvent<ProductDeletedEvent> envelopedEvent = new EnvelopedEvent<>();
        envelopedEvent.setEvent(event);
        runAfterCommit(() -> eventBus.emitEvent(envelopedEvent));
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

}
