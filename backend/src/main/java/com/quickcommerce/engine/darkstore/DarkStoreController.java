package com.quickcommerce.engine.darkstore;

import com.quickcommerce.engine.darkstore.dto.AdminDarkStoreDTO;
import com.quickcommerce.engine.darkstore.dto.AdminProductDTO;
import com.quickcommerce.engine.darkstore.dto.AddDarkStoreRequestDTO;
import com.quickcommerce.engine.darkstore.dto.AddDarkStoreResponseDTO;
import com.quickcommerce.engine.darkstore.dto.AddProductRequestDTO;
import com.quickcommerce.engine.darkstore.dto.AddProductResponseDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/dark-stores")
public class DarkStoreController {

    private final DarkStoreService darkStoreService;

    @GetMapping
    public ResponseEntity<List<AdminDarkStoreDTO>> getAllDarkStores() {
        return ResponseEntity.ok(darkStoreService.getAllDarkStores());
    }

    @GetMapping("/products")
    public ResponseEntity<List<AdminProductDTO>> getAllProducts() {
        return ResponseEntity.ok(darkStoreService.getAllProducts());
    }

    @PostMapping()
    public ResponseEntity<AddDarkStoreResponseDTO> addDarkStore(@Valid @RequestBody AddDarkStoreRequestDTO request){
        AddDarkStoreResponseDTO res = darkStoreService.addDarkStore(request);
        return ResponseEntity.ok().body(res);
    }

    /**
     * Adds product to the darkstore's inventory
     *
     */
    @PostMapping("/add")
    public ResponseEntity<AddProductResponseDTO> addProductInDarkstore(@Valid @RequestBody AddProductRequestDTO req){
        return ResponseEntity.ok().body(darkStoreService.addProductInDarkStore(req));
    }

}
