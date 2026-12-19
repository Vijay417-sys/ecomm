package com.ecomm.backend.config;

import com.ecomm.backend.entity.*;
import com.ecomm.backend.repository.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
@Profile("!prod & !live & !browser")
@ConditionalOnProperty(name = "app.seed-catalog", matchIfMissing = true)
@RequiredArgsConstructor
public class StarterCatalog implements CommandLineRunner {
  private final ProductRepository products;
  private final CategoryRepository categories;
  private final InventoryTransactionRepository inventory;
  private final ObjectMapper mapper;

  record Entry(String slug, String title, String category, BigDecimal price,
               int stock, String description, boolean featured) {}

  @Override
  @Transactional
  public void run(String... args) throws IOException {
    // Restore the original rupee values for products imported before decimal pricing.
    for (var old : products.findByPricePaiseGreaterThanAndPrice(0, BigDecimal.ZERO)) {
      old.setPrice(old.getPrice());
      if (old.groupRef == null) old.groupRef = category(old.getCategory());
      if (old.images.isEmpty() && old.getImage() != null && old.getImage().startsWith("/images/")) {
        var photo = new ProductImage();
        photo.url = old.getImage();
        old.images.add(photo);
      }
    }
    try (var stream = new ClassPathResource("catalog.json").getInputStream()) {
      for (var entry : mapper.readValue(stream, Entry[].class)) {
        String sku = "DEMO-" + entry.slug().toUpperCase(Locale.ROOT);
        if (products.existsBySku(sku)) continue;

        var product = new Product();
        product.sku = sku;
        product.brand = "Everyday Finds";
        product.featured = entry.featured();
        product.setTitle(entry.title());
        product.setDescription(entry.description());
        product.setStock(entry.stock());
        product.setPrice(entry.price());
        product.groupRef = category(entry.category());
        product.setCategory(product.groupRef.name);
        var photo = new ProductImage();
        photo.url = "/images/" + entry.slug() + ".jpg";
        product.setImage(photo.url);
        product.images.add(photo);
        products.save(product);

        var adjustment = new InventoryTransaction();
        adjustment.product = product;
        adjustment.balance = adjustment.delta = entry.stock();
        adjustment.reason = "Opening catalog stock";
        inventory.save(adjustment);
      }
    }
  }
  private Category category(String name) {
    return categories.findByNameIgnoreCase(name).orElseGet(() -> {
      var group = new Category();
      group.name = name;
      return categories.save(group);
    });
  }
}
