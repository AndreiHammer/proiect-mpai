package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.form.CatalogFilterForm;
import com.csie.proiectmpai.model.form.ProductForm;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.exception.DuplicateResourceException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    private ProductService productService;

    private Product cleanCode;
    private Product headphones;
    private Product outOfStockMouse;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, new MpaiShopMapper());

        cleanCode = Product.builder()
                .id(1L)
                .sku("BOOK-001")
                .name("Clean Code")
                .description("Maintainable software guide")
                .category(ProductCategory.BOOKS)
                .price(Money.ofRon(new BigDecimal("100.00")))
                .stockQuantity(15)
                .build();

        headphones = Product.builder()
                .id(2L)
                .sku("ELEC-001")
                .name("Wireless Headphones")
                .description("Active noise cancellation")
                .category(ProductCategory.ELECTRONICS)
                .price(Money.ofRon(new BigDecimal("200.00")))
                .stockQuantity(8)
                .build();

        outOfStockMouse = Product.builder()
                .id(3L)
                .sku("ACC-002")
                .name("Wireless Ergonomic Mouse")
                .description("Precision optical sensor")
                .category(ProductCategory.ACCESSORIES)
                .price(Money.ofRon(new BigDecimal("180.00")))
                .stockQuantity(0)
                .build();
    }

    @Test
    void getAllProductsMapsAndPreservesOrder() {
        when(productRepository.findAllByOrderByNameAsc(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(cleanCode, headphones, outOfStockMouse), inv.getArgument(0), 3));

        List<ProductDto> result = productService.getAllProducts(PageRequest.of(0, 12)).getContent();

        assertThat(result)
                .extracting(ProductDto::getSku)
                .containsExactly("BOOK-001", "ELEC-001", "ACC-002");
    }

    @Test
    void getProductByIdReturnsMappedDtoOrThrowsEntityNotFoundException() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(cleanCode));
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        ProductDto dto = productService.getProductById(1L);
        assertThat(dto.getSku()).isEqualTo("BOOK-001");
        assertThat(dto.getProductCategory()).isEqualTo(ProductCategory.BOOKS);

        assertThatThrownBy(() -> productService.getProductById(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void getFilteredProductCatalogHandlesNullAndEmptyFilters() {
        Pageable expectedPageable = PageRequest.of(0, 12, Sort.by(Sort.Direction.ASC, "name"));
        when(productRepository.findAll(ArgumentMatchers.<Specification<Product>>any(), eq(expectedPageable)))
                .thenAnswer(inv -> new PageImpl<>(List.of(cleanCode, headphones, outOfStockMouse), inv.getArgument(1), 3));

        assertThat(productService.getFilteredProductCatalog(null, PageRequest.of(0, 12)).getContent())
                .extracting(ProductDto::getSku)
                .containsExactly("BOOK-001", "ELEC-001", "ACC-002");
        assertThat(productService.getFilteredProductCatalog(new CatalogFilterForm(), PageRequest.of(0, 12)).getContent())
                .extracting(ProductDto::getSku)
                .containsExactly("BOOK-001", "ELEC-001", "ACC-002");

        verify(productRepository, times(2))
                .findAll(ArgumentMatchers.<Specification<Product>>any(), eq(expectedPageable));
        verify(productRepository, never()).findAllByOrderByNameAsc(any(Pageable.class));
    }

    @Test
    void getFilteredProductCatalogDelegatesToRepositoryWithSpecificationAndNameSort() {
        Pageable expectedPageable = PageRequest.of(0, 12, Sort.by(Sort.Direction.ASC, "name"));
        when(productRepository.findAll(ArgumentMatchers.<Specification<Product>>any(), eq(expectedPageable)))
                .thenAnswer(inv -> new PageImpl<>(List.of(cleanCode), inv.getArgument(1), 1));

        CatalogFilterForm filter = CatalogFilterForm.builder()
                .category(ProductCategory.BOOKS)
                .minPrice(new BigDecimal("50.00"))
                .maxPrice(new BigDecimal("150.00"))
                .keyword("  clean  ")
                .inStock(true)
                .build();

        List<ProductDto> result = productService.getFilteredProductCatalog(filter, PageRequest.of(0, 12)).getContent();

        assertThat(result)
                .extracting(ProductDto::getSku)
                .containsExactly("BOOK-001");
        verify(productRepository).findAll(ArgumentMatchers.<Specification<Product>>any(), eq(expectedPageable));
        verify(productRepository, never()).findAllByOrderByNameAsc(any(Pageable.class));
    }

    @Test
    void createProductSavesNewProductAndRejectsDuplicateSku() {
        ProductForm form = ProductForm.builder()
                .sku("  NEW-001 ")
                .name("  Domain-Driven Design ")
                .description("  Eric Evans ")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("150.5"))
                .stockQuantity(7)
                .build();

        when(productRepository.findBySkuIgnoreCase("NEW-001")).thenReturn(Optional.empty());
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(inv -> {
            Product saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        ProductDto created = productService.createProduct(form);

        assertThat(created.getId()).isEqualTo(10L);
        assertThat(created.getSku()).isEqualTo("NEW-001");
        assertThat(created.getName()).isEqualTo("Domain-Driven Design");
        assertThat(created.getDescription()).isEqualTo("Eric Evans");
        assertThat(created.getPrice().getAmount()).isEqualByComparingTo("150.50");
        assertThat(created.getPrice().getCurrency()).isEqualTo(CurrencyCode.RON);

        when(productRepository.findBySkuIgnoreCase("BOOK-001")).thenReturn(Optional.of(cleanCode));
        ProductForm duplicateForm = ProductForm.builder()
                .sku("BOOK-001")
                .name("Duplicate")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("10.00"))
                .stockQuantity(1)
                .build();

        assertThatThrownBy(() -> productService.createProduct(duplicateForm))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("BOOK-001");

        when(productRepository.findBySkuIgnoreCase("RACE-001")).thenReturn(Optional.empty());
        when(productRepository.saveAndFlush(any(Product.class)))
                .thenThrow(new DataIntegrityViolationException("unique sku"));
        ProductForm raceForm = ProductForm.builder()
                .sku("RACE-001")
                .name("Race")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("10.00"))
                .stockQuantity(1)
                .build();
        assertThatThrownBy(() -> productService.createProduct(raceForm))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("RACE-001");
    }

    @Test
    void updateProductUpdatesFieldsAllowsSameSkuRejectsConflictingSkuAndHandlesNullDescription() {
        ProductForm validUpdate = ProductForm.builder()
                .sku(" BOOK-001 ")
                .name(" Clean Code 2nd Ed ")
                .description(null)
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("115.2"))
                .stockQuantity(20)
                .build();

        when(productRepository.findById(1L)).thenReturn(Optional.of(cleanCode));
        when(productRepository.findBySkuIgnoreCase("BOOK-001")).thenReturn(Optional.of(cleanCode));
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductDto updated = productService.updateProduct(1L, validUpdate);

        assertThat(updated.getName()).isEqualTo("Clean Code 2nd Ed");
        assertThat(updated.getDescription()).isNull();
        assertThat(updated.getPrice().getAmount()).isEqualByComparingTo("115.20");
        assertThat(updated.getPrice().getCurrency()).isEqualTo(CurrencyCode.RON);
        assertThat(updated.getStockQuantity()).isEqualTo(20);

        ProductForm conflictingSku = ProductForm.builder()
                .sku("ELEC-001")
                .name("Clean Code")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("100.00"))
                .stockQuantity(10)
                .build();
        when(productRepository.findBySkuIgnoreCase("ELEC-001")).thenReturn(Optional.of(headphones));

        assertThatThrownBy(() -> productService.updateProduct(1L, conflictingSku))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("ELEC-001");

        when(productRepository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> productService.updateProduct(404L, validUpdate))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void deleteProductDeletesExistingOrThrowsWhenMissing() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(cleanCode));
        productService.deleteProduct(1L);
        verify(productRepository).delete(cleanCode);

        when(productRepository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> productService.deleteProduct(404L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void getAllProductsPageableNormalizesPageableAndMapsResults() {
        Pageable oversizedAndSorted = PageRequest.of(0, 500, Sort.by(Sort.Direction.DESC, "id"));
        when(productRepository.findAllByOrderByNameAsc(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(headphones), inv.getArgument(0), 1));

        Page<ProductDto> page = productService.getAllProducts(oversizedAndSorted);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findAllByOrderByNameAsc(pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();
        assertThat(page.getContent()).extracting(ProductDto::getSku).containsExactly("ELEC-001");
        assertThat(page.getTotalElements()).isEqualTo(1L);
    }

    @Test
    void getFilteredProductCatalogPageableAppliesNameSortAndMapsResults() {
        CatalogFilterForm filter = CatalogFilterForm.builder()
                .category(ProductCategory.ELECTRONICS)
                .build();
        when(productRepository.findAll(ArgumentMatchers.<Specification<Product>>any(), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(headphones), inv.getArgument(1), 1));

        Page<ProductDto> page = productService.getFilteredProductCatalog(
                filter, PageRequest.of(0, 12, Sort.by(Sort.Direction.DESC, "price")));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findAll(ArgumentMatchers.<Specification<Product>>any(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(12);
        assertThat(pageableCaptor.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Direction.ASC, "name"));
        assertThat(page.getContent()).extracting(ProductDto::getSku).containsExactly("ELEC-001");
    }
}
