package com.quickcommerce.engine.auth.service;

import com.quickcommerce.engine.common.exceptions.CustomerNotFoundException;
import com.quickcommerce.engine.common.exceptions.UserNotFoundException;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.common.enums.Role;
import com.quickcommerce.engine.user.model.User;
import com.quickcommerce.engine.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class MyUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UserNotFoundException {

        User user = userRepository
                .findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));;

        // load the user profile based on role ( customer , packer , deliveryPartner for others )
        if(Objects.equals(user.getRole(), Role.CUSTOMER)){
            // load customer
            CustomerProfile customer =  customerRepository.findByUser_Id(user.getId())
                    .orElseThrow(() -> new CustomerNotFoundException("userId : " + user.getId()));

            user.setRoleId(customer.getId());
        }


    return new CustomUserDetails(user);
    }
}
