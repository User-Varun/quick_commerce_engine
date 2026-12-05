package com.quickcommerce.engine.customer;

import com.quickcommerce.engine.common.exceptions.*;
import com.quickcommerce.engine.customer.dto.*;
import com.quickcommerce.engine.customer.model.CartItem;
import com.quickcommerce.engine.customer.model.CustomerAddress;
import com.quickcommerce.engine.customer.model.CustomerCart;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CartItemRepository;
import com.quickcommerce.engine.customer.repository.CustomerAddressRepository;
import com.quickcommerce.engine.customer.repository.CustomerCartRepository;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.darkstore.DarkStoreService;
import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.inventory.DarkStoreInventoryRepository;
import com.quickcommerce.engine.inventory.model.InventoryItem;
import com.quickcommerce.engine.product.model.Product;
import com.quickcommerce.engine.product.ProductRepository;
import com.quickcommerce.engine.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final CustomerAddressRepository customerAddressRepository;
    private final CustomerCartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final DarkStoreService darkStoreService;
    private final DarkStoreInventoryRepository darkStoreInventoryRepository;

    @Transactional(readOnly = true)
    public CustomerProfileResponse getCustomerProfile(long customerId) {
        CustomerProfile customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("customerId: " + customerId));

        CustomerAddress defaultAddress = customer.getAddresses().stream()
                .filter(address -> Boolean.TRUE.equals(address.getIsDefault()))
                .findFirst()
                .orElse(null);

        List<CustomerAddressResponse> addresses = customer.getAddresses().stream()
                .map(address -> new CustomerAddressResponse(
                        address.getId(),
                        address.getLatitude(),
                        address.getLongitude(),
                        Boolean.TRUE.equals(address.getIsDefault())))
                .toList();

        CustomerDefaultAddressResponse addressResponse = defaultAddress == null
                ? null
                : new CustomerDefaultAddressResponse(
                        defaultAddress.getId(),
                        defaultAddress.getLatitude(),
                        defaultAddress.getLongitude());

        User user = customer.getUser();
        return new CustomerProfileResponse(user.getUsername(), user.getEmail(), addressResponse, addresses);
    }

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
        DarkStore darkStore = darkStoreService.getNearestStore(address.getLatitude(), address.getLongitude())
                .orElseThrow(() -> new DarkstoreNotFoundException(
                        "No store delivers to the default address"));


        // check if item present in the inventory at nearest darkstore
        InventoryItem item = darkStoreInventoryRepository
                .findByDarkStoreIdAndProductId(darkStore.getId() , request.getProductId())
                .orElseThrow(() -> new InventoryItemNotFoundException(
                        "productId: " + request.getProductId()));

        if (item.getOnHandQuantity() - item.getReservedQuantity() < request.getQuantity()) {
            throw new OutOfStockException(item.getProduct().getName() + " is out of stock");
        }


        // find customer cart
        CustomerCart cart =  cartRepository.findByCustomerId(customer.getId()).orElseThrow(() -> new CartNotFoundException(String.valueOf(customer.getId())));


        // check if product exists in customer's cart
        CartItem cartItem = cartItemRepository
                .findByCartIdAndProductId(cart.getId(), request.getProductId())
                .orElse(null);


        if(cartItem != null){
            int nextQuantity = cartItem.getQuantity() + request.getQuantity();
            if (nextQuantity > item.getOnHandQuantity() - item.getReservedQuantity()) {
                throw new OutOfStockException(item.getProduct().getName() + " is out of stock");
            }
            cartItem.setQuantity(nextQuantity);


        }else{
            cartItem = new CartItem();

            cartItem.setQuantity(request.getQuantity());
            cartItem.setCart(cart);

            Product product = productRepository.findById(request.getProductId())
                    .orElseThrow(() -> new ProductNotFoundException(String.valueOf(request.getProductId())));

            cartItem.setProduct(product);
        }

        // save the item;
        CartItem saved = cartItemRepository.save(cartItem);

        return "Saved to cart Successfully, Quantity: " + saved.getQuantity();
    }

    @Transactional
    public String addAddress(long userId, AddCustomerAddresssRequest req){
        double lat = req.lat();
        double lng = req.lng();
        boolean isDefault = req.isDefault();

        CustomerProfile customerProfile = customerRepository.findLockedByUserId(userId)
                .orElseThrow(() -> new CustomerNotFoundException("userId: " + userId));

        if (customerProfile.getAddresses().size() >= 3) {
            throw new CustomerAddressLimitException("You can save up to 3 addresses.");
        }

        if (customerProfile.getAddresses().isEmpty()) {
            isDefault = true;
        }
        if (isDefault) {
            customerProfile.getAddresses().forEach(address -> address.setIsDefault(false));
        }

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
    public void setDefaultAddress(long customerId, long addressId) {
        CustomerProfile customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("customerId: " + customerId));
        CustomerAddress selectedAddress = customer.getAddresses().stream()
                .filter(address -> address.getId().equals(addressId))
                .findFirst()
                .orElseThrow(() -> new CustomerAddressNotFoundException(
                        "Address not found for this customer"));

        customer.getAddresses().forEach(address -> address.setIsDefault(address.equals(selectedAddress)));
        customerRepository.save(customer);
    }

    @Transactional
    public void deleteAddress(long userId, long addressId) {
        CustomerProfile customer = customerRepository.findLockedByUserId(userId)
                .orElseThrow(() -> new CustomerNotFoundException("userId: " + userId));
        CustomerAddress address = customer.getAddresses().stream()
                .filter(savedAddress -> savedAddress.getId().equals(addressId))
                .findFirst()
                .orElseThrow(() -> new CustomerAddressNotFoundException(
                        "Address not found for this customer"));

        boolean deletingDefault = Boolean.TRUE.equals(address.getIsDefault());
        customer.getAddresses().remove(address);
        if (deletingDefault) {
            customer.getAddresses().stream()
                    .findFirst()
                    .ifPresent(nextDefault -> nextDefault.setIsDefault(true));
        }
        customerAddressRepository.delete(address);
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
            temp.setAvailableQuantity(item.getOnHandQuantity() - item.getReservedQuantity());

             responses.add(temp);
        });


        return responses;
    }

    @Transactional
    public List<CartItemDto> getCustomerCartProducts(long customerId){

        CustomerProfile customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("customer Id: " + customerId));

        if (customer.getCart() == null) {
            return List.of();
        }

        List<CartItem> cartItems = customer.getCart().getItems();

        List<CartItemDto> response = new ArrayList<>();

        cartItems.forEach((item) -> {
            CartItemDto temp = new CartItemDto();

            temp.setItemId(item.getId());
            temp.setProductId(item.getProduct().getId());
            temp.setName(item.getProduct().getName());
            temp.setCategory(item.getProduct().getCategory());
            temp.setPrice(item.getProduct().getPrice());
            temp.setQuantity(item.getQuantity());

            response.add(temp);
        });
        return response;
    }

    @Transactional
    public void setCartQuantity(long customerId, long productId, int quantity) {
        CustomerProfile customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("customerId: " + customerId));
        CustomerCart cart = cartRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new CartNotFoundException(String.valueOf(customer.getId())));
        CartItem cartItem = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElseThrow(() -> new ProductNotFoundException("productId: " + productId));

        if (quantity == 0) {
            cartItemRepository.delete(cartItem);
            return;
        }

        CustomerAddress address = getDefaultAddress(customer);
        DarkStore store = darkStoreService.getNearestStore(address.getLatitude(), address.getLongitude())
                .orElseThrow(() -> new DarkstoreNotFoundException(
                        "No store delivers to the default address"));
        InventoryItem inventory = darkStoreInventoryRepository
                .findByDarkStoreIdAndProductId(store.getId(), productId)
                .orElseThrow(() -> new InventoryItemNotFoundException("productId: " + productId));

        if (quantity > inventory.getOnHandQuantity() - inventory.getReservedQuantity()) {
            throw new OutOfStockException(inventory.getProduct().getName() + " is out of stock");
        }

        cartItem.setQuantity(quantity);
        cartItemRepository.save(cartItem);
    }

    private CustomerAddress getDefaultAddress(CustomerProfile customer){
        return customer.getAddresses()
                .stream()
                .filter(address -> Boolean.TRUE.equals(address.getIsDefault()))
                .findFirst()
                .orElseThrow(() -> new CustomerAddressNotFoundException(
                        "No default address found"
                ));
    }


}
