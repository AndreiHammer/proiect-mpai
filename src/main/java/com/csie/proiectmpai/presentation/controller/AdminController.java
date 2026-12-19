package com.csie.proiectmpai.presentation.controller;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.PageResponseDto;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.model.dto.UserCartDto;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.form.ProductForm;
import com.csie.proiectmpai.model.form.PromotionForm;
import com.csie.proiectmpai.service.AuditService;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.service.MpaiShopMapper;
import com.csie.proiectmpai.service.ProductService;
import com.csie.proiectmpai.service.PromotionService;
import com.csie.proiectmpai.service.UserService;
import com.csie.proiectmpai.exception.DuplicateResourceException;
import com.csie.proiectmpai.utils.Constants;
import com.csie.proiectmpai.utils.PaginationUtils;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ProductService productService;
    private final PromotionService promotionService;
    private final AuditService auditService;
    private final CartService cartService;
    private final UserService userService;
    private final MpaiShopMapper mpaiShopMapper;

    @GetMapping
    public String adminHome() {
        return "redirect:/admin/products";
    }

    @GetMapping("/products")
    public ModelAndView showProducts(
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return buildProductsView(new ProductForm(), pageable);
    }

    @GetMapping("/products/{productId}/edit")
    public ModelAndView editProduct(@PathVariable Long productId, RedirectAttributes redirectAttributes) {
        try {
            final ProductDto product = productService.getProductById(productId);
            return buildProductsView(mpaiShopMapper.toProductForm(product), PaginationUtils.unsorted(null));
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
            return new ModelAndView("redirect:/admin/products");
        }
    }

    @PostMapping("/products")
    public ModelAndView saveProduct(@Valid @ModelAttribute(Constants.MODEL_PRODUCT_FORM) ProductForm productForm,
                                    BindingResult bindingResult,
                                    RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return buildProductsView(productForm, PaginationUtils.unsorted(null));
        }

        try {
            if (productForm.getId() == null) {
                final ProductDto created = productService.createProduct(productForm);
                redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS,
                        "Product '" + created.getName() + "' created.");
            } else {
                final ProductDto updated = productService.updateProduct(productForm.getId(), productForm);
                redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS,
                        "Product '" + updated.getName() + "' updated.");
            }
        } catch (IllegalArgumentException | DuplicateResourceException | EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
        }

        return new ModelAndView("redirect:/admin/products");
    }

    @PostMapping("/products/{productId}/delete")
    public String deleteProduct(@PathVariable Long productId, RedirectAttributes redirectAttributes) {
        try {
            productService.deleteProduct(productId);
            redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS, "Product deleted.");
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
        }
        return "redirect:/admin/products";
    }

    @GetMapping("/promotions")
    public ModelAndView showPromotions(
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return buildPromotionsView(new PromotionForm(), pageable);
    }

    @GetMapping("/promotions/{promotionId}/edit")
    public ModelAndView editPromotion(@PathVariable Long promotionId, RedirectAttributes redirectAttributes) {
        try {
            final PromotionDto promotion = promotionService.getPromotionById(promotionId);
            return buildPromotionsView(mpaiShopMapper.toPromotionForm(promotion), PaginationUtils.unsorted(null));
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
            return new ModelAndView("redirect:/admin/promotions");
        }
    }

    @PostMapping("/promotions")
    public ModelAndView savePromotion(
            @Valid @ModelAttribute(Constants.MODEL_PROMOTION_FORM) PromotionForm promotionForm,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return buildPromotionsView(promotionForm, PaginationUtils.unsorted(null));
        }

        try {
            if (promotionForm.getId() == null) {
                final PromotionDto created = promotionService.createPromotion(promotionForm);
                redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS,
                        "Promotion '" + created.getName() + "' created.");
            } else {
                final PromotionDto updated = promotionService.updatePromotion(promotionForm.getId(), promotionForm);
                redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS,
                        "Promotion '" + updated.getName() + "' updated.");
            }
        } catch (IllegalArgumentException | DuplicateResourceException | EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
        }

        return new ModelAndView("redirect:/admin/promotions");
    }

    @PostMapping("/promotions/{promotionId}/toggle")
    public String togglePromotion(@PathVariable Long promotionId, RedirectAttributes redirectAttributes) {
        try {
            final PromotionDto toggled = promotionService.toggleActive(promotionId);
            redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS,
                    String.format("Promotion '%s' is now %s.",
                            toggled.getName(),
                            toggled.isActive() ? "active" : "inactive"));
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
        }
        return "redirect:/admin/promotions";
    }

    @PostMapping("/promotions/{promotionId}/delete")
    public String deletePromotion(@PathVariable Long promotionId, RedirectAttributes redirectAttributes) {
        try {
            promotionService.deletePromotion(promotionId);
            redirectAttributes.addFlashAttribute(Constants.FLASH_SUCCESS, "Promotion deleted.");
        } catch (EntityNotFoundException ex) {
            redirectAttributes.addFlashAttribute(Constants.FLASH_ERROR, ex.getMessage());
        }
        return "redirect:/admin/promotions";
    }

    @GetMapping("/audit")
    public ModelAndView showAuditLog(
            @RequestParam(required = false) AuditEventType eventType,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ADMIN_AUDIT);
        final PageResponseDto<AuditEventDto> eventsPage = PageResponseDto.from(
                auditService.getEventsByType(eventType, pageable));
        modelAndView.addObject(Constants.MODEL_AUDIT_EVENTS, eventsPage.getContent());
        modelAndView.addObject(Constants.MODEL_PAGINATION, eventsPage);
        modelAndView.addObject(Constants.MODEL_AUDIT_TYPES, AuditEventType.values());
        modelAndView.addObject(Constants.MODEL_SELECTED_EVENT_TYPE, eventType);
        return modelAndView;
    }

    @GetMapping("/carts")
    public ModelAndView showCustomerCarts(
            @RequestParam(required = false) Long userId,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ADMIN_CARTS);
        final PageResponseDto<UserCartDto> cartsPage = PageResponseDto.from(
                cartService.getAllCustomerCarts(userId, pageable));
        modelAndView.addObject(Constants.MODEL_USER_CARTS, cartsPage.getContent());
        modelAndView.addObject(Constants.MODEL_PAGINATION, cartsPage);
        modelAndView.addObject(Constants.MODEL_CUSTOMERS, userService.getAllCustomers());
        modelAndView.addObject(Constants.MODEL_SELECTED_USER_ID, userId);
        return modelAndView;
    }

    private ModelAndView buildProductsView(ProductForm productForm, Pageable pageable) {
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ADMIN_PRODUCTS);
        final PageResponseDto<ProductDto> productsPage = PageResponseDto.from(productService.getAllProducts(pageable));
        modelAndView.addObject(Constants.MODEL_PRODUCTS, productsPage.getContent());
        modelAndView.addObject(Constants.MODEL_PAGINATION, productsPage);
        modelAndView.addObject(Constants.MODEL_PRODUCT_FORM, productForm);
        modelAndView.addObject(Constants.MODEL_CATEGORIES, ProductCategory.values());
        return modelAndView;
    }

    private ModelAndView buildPromotionsView(PromotionForm promotionForm, Pageable pageable) {
        final ModelAndView modelAndView = new ModelAndView(Constants.VIEW_ADMIN_PROMOTIONS);
        final PageResponseDto<PromotionDto> promotionsPage = PageResponseDto.from(
                promotionService.getAllPromotions(pageable));
        modelAndView.addObject(Constants.MODEL_PROMOTIONS, promotionsPage.getContent());
        modelAndView.addObject(Constants.MODEL_PAGINATION, promotionsPage);
        modelAndView.addObject(Constants.MODEL_PROMOTION_FORM, promotionForm);
        modelAndView.addObject(Constants.MODEL_CATEGORIES, ProductCategory.values());
        modelAndView.addObject(Constants.MODEL_PROMOTION_TYPES, PromotionType.values());
        return modelAndView;
    }
}
