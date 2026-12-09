package com.quickcommerce.engine.darkstore;

import com.quickcommerce.engine.darkstore.dto.AddDarkStoreRequestDTO;
import com.quickcommerce.engine.darkstore.dto.AddDarkStoreResponseDTO;
import com.quickcommerce.engine.darkstore.dto.AddProductRequestDTO;
import com.quickcommerce.engine.darkstore.dto.AddProductResponseDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/dark-stores")
public class DarkStoreController {

    private final DarkStoreService darkStoreService;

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
