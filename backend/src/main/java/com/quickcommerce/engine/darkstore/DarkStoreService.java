package com.quickcommerce.engine.darkstore;

import com.quickcommerce.engine.common.exceptions.DarkstoreNotFoundException;
import com.quickcommerce.engine.common.exceptions.InvalidArgumentException;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.darkstore.dto.AddDarkStoreRequestDTO;
import com.quickcommerce.engine.customer.dto.GetNearestStoreRequest;
import com.quickcommerce.engine.darkstore.dto.AddDarkStoreResponseDTO;
import com.quickcommerce.engine.darkstore.dto.AddProductRequestDTO;
import com.quickcommerce.engine.darkstore.dto.AddProductResponseDTO;
import com.quickcommerce.engine.darkstore.dto.AdminDarkStoreDTO;
import com.quickcommerce.engine.darkstore.dto.AdminProductDTO;
import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.darkstore.model.Product;
import com.quickcommerce.engine.darkstore.repository.DarkStoreRepository;
import com.quickcommerce.engine.darkstore.repository.ProductRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DarkStoreService {

    private final DarkStoreRepository darkStoreRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;

    public AddDarkStoreResponseDTO addDarkStore(AddDarkStoreRequestDTO request){
        DarkStore ds = new DarkStore();

        ds.setName(request.getName());
        ds.setActive(true);
        ds.setDeliveryRadiusMeters(request.getDeliveryRadiusMeters());
        ds.setLatitude(BigDecimal.valueOf(request.getLatitude()));
        ds.setLongitude(BigDecimal.valueOf(request.getLongitude()));

        DarkStore saved  = darkStoreRepository.save(ds);

        return new AddDarkStoreResponseDTO(saved.getId());
    }

    @Transactional(readOnly = true)
    public List<AdminDarkStoreDTO> getAllDarkStores() {
        return darkStoreRepository.findAllByOrderByIdAsc().stream()
                .map(store -> new AdminDarkStoreDTO(
                        store.getId(),
                        store.getName(),
                        store.getLatitude(),
                        store.getLongitude(),
                        store.getDeliveryRadiusMeters(),
                        store.getActive()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminProductDTO> getAllProducts() {
        return productRepository.findAllWithDarkStore().stream()
                .map(product -> new AdminProductDTO(
                        product.getId(),
                        product.getDarkStore().getId(),
                        product.getDarkStore().getName(),
                        product.getName(),
                        product.getOnHandQuantity(),
                        product.getReservedQuantity(),
                        product.getPrice(),
                        product.isActive()))
                .toList();
    }


    public Optional<DarkStore> getNearestStore(@Valid @RequestBody GetNearestStoreRequest request){

        // for small no of darkstore loading each one is fine but for large no use the geospatial query
        return darkStoreRepository.findAll().stream()
                .filter(entry -> entry.getActive() == true)
                .map(store -> Map.entry(
                        store,
                        distanceInMeters(
                                request.getCustomerLatitude() ,
                                request.getCustomerLongitude(),
                                store.getLatitude().doubleValue() ,
                                store.getLongitude().doubleValue()
                        )
                ))
                .filter(entry -> entry.getValue() <= entry.getKey().getDeliveryRadiusMeters())
                .min(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey);
    }


    // used for internal use only
    public Optional<DarkStore> getNearestStore(double latitude , double longitude){

        // for small no of darkstore loading each one is fine but for large no use the geospatial query
        return darkStoreRepository.findAll().stream()
                .filter(entry -> entry.getActive() == true)
                .map(store -> Map.entry(
                        store,
                        distanceInMeters(
                                latitude ,
                                longitude,
                                store.getLatitude().doubleValue() ,
                                store.getLongitude().doubleValue()
                        )
                ))
                .filter(entry -> entry.getValue() <= entry.getKey().getDeliveryRadiusMeters())
                .min(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey);
    }

    // using the Haversine formula
    private double distanceInMeters(double lat1 , double lng1 , double lat2 , double lng2){
        double earthRadiusMeters = 6_371_000;
        double latDifference = Math.toRadians(lat2 - lat1);
        double lngDifference = Math.toRadians(lng2 - lng1);

        double a = Math.sin(latDifference / 2) * Math.sin(latDifference / 2)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.sin(lngDifference / 2) * Math.sin(lngDifference / 2);

        return earthRadiusMeters * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }


    // implement
    // 1. addProductToDarkSTore
    public AddProductResponseDTO addProductInDarkStore(AddProductRequestDTO req){

        if(req.getQuantity() < 0) throw new InvalidArgumentException("quantity cannot be less than 0");
        if(req.getPrice() < 0) throw new InvalidArgumentException("price cannot be less than zero");

        Product existingProduct = productRepository.
                findByDarkStoreIdAndNameAndActiveTrue(req.getDarkStoreId(), req.getName())
                .orElse(null);

        AddProductResponseDTO response = new AddProductResponseDTO();

            if (existingProduct != null) {

                response.setProductId(existingProduct.getId());
                response.setDarkstoreId(existingProduct.getDarkStore().getId());
                response.setName(existingProduct.getName());
                response.setOnHandQuantity(String.valueOf(existingProduct.getOnHandQuantity()));
                response.setPrice(existingProduct.getPrice());

                return response;
            }


        DarkStore darkStore = darkStoreRepository.findById(req.getDarkStoreId())
                .orElseThrow(() -> new DarkstoreNotFoundException(" " + req.getDarkStoreId()));



        Product product = new Product();
        product.setActive(true);
        product.setDarkStore(darkStore);
        product.setName(req.getName());
        product.setOnHandQuantity(req.getQuantity());
        product.setReservedQuantity(0); // Required because @Column(nullable = false)
        product.setPrice(req.getPrice());

        Product savedProduct = productRepository.save(product);


        // reusing the response dto object
        response.setProductId(savedProduct.getId());
        response.setDarkstoreId(savedProduct.getDarkStore().getId());
        response.setName(savedProduct.getName());
        response.setOnHandQuantity(String.valueOf(savedProduct.getOnHandQuantity()));
        response.setPrice(savedProduct.getPrice());

        return response;
    }
}
