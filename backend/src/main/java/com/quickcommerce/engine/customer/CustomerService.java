package com.quickcommerce.engine.customer;

import com.quickcommerce.engine.common.exceptions.*;
import com.quickcommerce.engine.customer.dto.*;
import com.quickcommerce.engine.customer.model.CartItem;
import com.quickcommerce.engine.customer.model.CustomerAddress;
import com.quickcommerce.engine.customer.model.CustomerCart;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CartItemRepository;
import com.quickcommerce.engine.customer.repository.CustomerCartRepository;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.darkstore.DarkStoreRepository;
import com.quickcommerce.engine.darkstore.DarkStoreService;
import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.inventory.DarkStoreInventoryRepository;
import com.quickcommerce.engine.inventory.model.InventoryItem;
import com.quickcommerce.engine.product.model.Product;
import com.quickcommerce.engine.product.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final CustomerCartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final DarkStoreService darkStoreService;
    private final DarkStoreInventoryRepository darkStoreInventoryRepository;


    @Transactional
    public String addProductToCart(Long userId , AddToCartRequest request){

        // check for invalid quantity
        if(request.getQuantity() <= 0) throw new InvalidQuantityException(String.valueOf(request.getQuantity()));

        // find user's coords
        CustomerProfile customer = customerRepository.findByUser_Id(userId)
                .orElseThrow(() -> new UserNotFoundException(String.valueOf(userId)));


        // handle customer with no saved address
        if (customer.getAddresses() == null || customer.getAddresses().isEmpty()) {
            throw new CustomerAddressNotFoundException("no saved address found");
        }

       CustomerAddress address = getDefaultAddress(customer);


        // get nearest darkstore
        DarkStore darkStore = darkStoreService.getNearestStore(address.getLatitude() , address.getLongitude()).orElse(null);

        // if darkstore not found
        if(darkStore == null) return "darkstore not found , can't add item to cart";


        // check if item present in the inventory at nearest darkstore
        InventoryItem item = darkStoreInventoryRepository
                .findByDarkStoreIdAndProductId(darkStore.getId() , request.getProductId())
                .orElse(null);

        if(item == null) return "no item found with given product id or item not available at darkstore";

        // quantity should not exceed the inventory's on hand quantity;
        if(item.getOnHandQuantity() < request.getQuantity()) throw new OutOfStockException(item.getProduct().getName() +  " is out of stock");


        // find customer cart
        CustomerCart cart =  cartRepository.findByCustomerId(customer.getId()).orElseThrow(() -> new CartNotFoundException(String.valueOf(customer.getId())));


        // check if product exists in customer's cart
        CartItem cartItem  = cartItemRepository.findByProductId(request.getProductId()).orElse(null);


        if(cartItem != null){
            // increase quantity;
            if(item.getOnHandQuantity() > request.getQuantity()){
                cartItem.setQuantity(item.getOnHandQuantity());
            }else{
                cartItem.setQuantity(cartItem.getQuantity() + request.getQuantity());
            }


        }else{
            cartItem = new CartItem();

            cartItem.setQuantity(request.getQuantity());
            cartItem.setCart(cart);

            Product product = productRepository.findById(request.getProductId()).orElse(null);

            if(product == null) return "can't find product in the repository, so can't add product to cart";

            cartItem.setProduct(product);
        }

        // save the item;
        CartItem saved = cartItemRepository.save(cartItem);

        return "Saved to cart Successfully, Quantity: " + saved.getQuantity();
    }

    @Transactional
    public String addAddress(AddCustomerAddresssRequest req){

        long userId = req.userId();
        double lat = req.lat();
        double lng = req.lng();
        boolean isDefault = req.isDefault();

        CustomerProfile customerProfile = customerRepository.findByUser_Id(userId).orElse(null);

        System.out.println(userId);
        if(customerProfile == null) return "user Profile not found";

        CustomerAddress address = new CustomerAddress();

        address.setCustomer(customerProfile);
        address.setLatitude(lat);
        address.setLongitude(lng);
        address.setIsDefault(isDefault);

        customerProfile.getAddresses().add(address);

        customerRepository.save(customerProfile);

        return "address saved successfully";
    }

    @Transactional
    public List<GetProductsResponse> getProducts(long customerId){
        // load customer
        CustomerProfile customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("customerId: " + customerId));

        CustomerAddress defaultAddress = getDefaultAddress(customer);

        double lat = defaultAddress.getLatitude();
        double lng = defaultAddress.getLongitude();

        // find nearest darkstore
        DarkStore darkStore = darkStoreService.getNearestStore(lat , lng)
                .orElseThrow(() -> new DarkstoreNotFoundException("lat and lng :" + lat + " " + lng));

        // get all products from that darkstore
        List<InventoryItem> items = darkStoreInventoryRepository.findAllByDarkStoreId(darkStore.getId())
                .orElseThrow(() -> new ProductNotFoundException("no products found at the darkstore"));


        List<GetProductsResponse> responses = new ArrayList<>();

        items.forEach((item) -> {
            GetProductsResponse temp = new GetProductsResponse();

            temp.setDarkStoreId(item.getDarkStore().getId());
            temp.setProductId(item.getProduct().getId());
            temp.setName(item.getProduct().getName());
            temp.setPrice(item.getProduct().getPrice());
            temp.setCategory(item.getProduct().getCategory());
            temp.setOnHandQuantity(item.getOnHandQuantity());
            temp.setReservedQuantity(item.getReservedQuantity());

             responses.add(temp);
        });


        return responses;
    }

    @Transactional
    public List<CartItemDto> getCustomerCartProducts(long customerId){

        CustomerProfile customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("customer Id: " + customerId));

        List<CartItem> cartItems = customer.getCart().getItems();

        List<CartItemDto> response = new ArrayList<>();

        cartItems.forEach((item) -> {
            CartItemDto temp = new CartItemDto();

            temp.setItemId(item.getId());
            temp.setName(item.getProduct().getName());
            temp.setCategory(item.getProduct().getCategory());
            temp.setPrice(item.getProduct().getPrice());
            temp.setQuantity(item.getQuantity());

            response.add(temp);
        });
        return response;
    }

    private CustomerAddress getDefaultAddress(CustomerProfile customer){
        return customer.getAddresses()
                .stream()
                .filter(CustomerAddress::getIsDefault)
                .findFirst()
                .orElseThrow(() -> new CustomerAddressNotFoundException(
                        "No default address found"
                ));
    }
}
