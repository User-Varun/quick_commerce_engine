package com.quickcommerce.engine.customer;

import com.quickcommerce.engine.common.exceptions.CustomerAddressNotFoundException;
import com.quickcommerce.engine.customer.model.CustomerAddress;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CustomerAddressRepository;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.common.enums.Role;
import com.quickcommerce.engine.user.model.User;
import com.quickcommerce.engine.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CustomerAddressDeletionTest {

    @Autowired private CustomerService customerService;
    @Autowired private UserRepository userRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private CustomerAddressRepository addressRepository;

    private record CustomerFixture(
            long userId,
            long customerId,
            long defaultAddressId,
            long otherAddressId) {}

    @Test
    void deletesOwnedDefaultAddressAndSelectsAnotherDefault() {
        CustomerFixture fixture = createCustomerWithTwoAddresses();

        customerService.deleteAddress(fixture.userId(), fixture.defaultAddressId());

        assertFalse(addressRepository.existsById(fixture.defaultAddressId()));
        var addresses = addressRepository.findAllByCustomer_Id(fixture.customerId());
        assertEquals(1, addresses.size());
        assertEquals(fixture.otherAddressId(), addresses.get(0).getId());
        assertTrue(addresses.get(0).getIsDefault());
    }

    @Test
    void cannotDeleteAddressOwnedByAnotherCustomer() {
        CustomerFixture owner = createCustomerWithTwoAddresses();
        CustomerFixture otherCustomer = createCustomerWithTwoAddresses();

        assertThrows(
                CustomerAddressNotFoundException.class,
                () -> customerService.deleteAddress(otherCustomer.userId(), owner.defaultAddressId()));
        assertTrue(addressRepository.existsById(owner.defaultAddressId()));
    }

    private CustomerFixture createCustomerWithTwoAddresses() {
        User user = new User();
        user.setUsername("Address test customer");
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPassword_hash("test-hash");
        user.setRole(Role.CUSTOMER);
        user.setActive(true);
        userRepository.saveAndFlush(user);

        CustomerProfile customer = new CustomerProfile();
        customer.setUser(user);
        customer.setAddresses(new java.util.ArrayList<>());

        CustomerAddress defaultAddress = new CustomerAddress();
        defaultAddress.setCustomer(customer);
        defaultAddress.setLatitude(1.0);
        defaultAddress.setLongitude(2.0);
        defaultAddress.setIsDefault(true);
        customer.getAddresses().add(defaultAddress);

        CustomerAddress otherAddress = new CustomerAddress();
        otherAddress.setCustomer(customer);
        otherAddress.setLatitude(3.0);
        otherAddress.setLongitude(4.0);
        otherAddress.setIsDefault(false);
        customer.getAddresses().add(otherAddress);

        CustomerProfile savedCustomer = customerRepository.saveAndFlush(customer);
        var addresses = addressRepository.findAllByCustomer_Id(savedCustomer.getId());
        Long defaultAddressId = addresses.stream()
                .filter(address -> Boolean.TRUE.equals(address.getIsDefault()))
                .findFirst()
                .orElseThrow()
                .getId();
        Long otherAddressId = addresses.stream()
                .filter(address -> !Boolean.TRUE.equals(address.getIsDefault()))
                .findFirst()
                .orElseThrow()
                .getId();
        return new CustomerFixture(user.getId(), savedCustomer.getId(), defaultAddressId, otherAddressId);
    }


}
