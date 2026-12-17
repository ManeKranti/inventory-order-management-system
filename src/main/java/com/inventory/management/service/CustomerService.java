package com.inventory.management.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inventory.management.dto.CustomerOrderHistoryResponse;
import com.inventory.management.dto.CustomerOrderResponse;
import com.inventory.management.dto.CustomerRequest;
import com.inventory.management.dto.CustomerResponse;
import com.inventory.management.entity.Customer;
import com.inventory.management.entity.CustomerOrder;
import com.inventory.management.entity.OrderStatus;
import com.inventory.management.exception.DuplicateResourceException;
import com.inventory.management.exception.ResourceNotFoundException;
import com.inventory.management.repository.CustomerOrderRepository;
import com.inventory.management.repository.CustomerRepository;

/**
 * Business logic for customers. ADMIN and STAFF can use it.
 * Only ADMIN can update a customer.
 */
@Service
@PreAuthorize("hasAnyRole('ADMIN','STAFF')")
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerOrderRepository customerOrderRepository;

    public CustomerService(CustomerRepository customerRepository,
                           CustomerOrderRepository customerOrderRepository) {
        this.customerRepository = customerRepository;
        this.customerOrderRepository = customerOrderRepository;
    }

    // ---------- reading ----------

    /** Searches by name, phone, email or city, one page at a time (sorted by name). */
    @Transactional(readOnly = true)
    public Page<CustomerResponse> search(String keyword, int page, int size) {
        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Pageable pageable = PageRequest.of(Math.max(page, 0), size, Sort.by("name").ascending());
        return customerRepository.search(cleanKeyword, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public CustomerResponse findById(Long id) {
        return toResponse(getCustomer(id));
    }

    /** Fills the edit form with the current values. */
    @Transactional(readOnly = true)
    public CustomerRequest getRequestForEdit(Long id) {
        Customer customer = getCustomer(id);
        CustomerRequest request = new CustomerRequest();
        request.setName(customer.getName());
        request.setEmail(customer.getEmail());
        request.setPhone(customer.getPhone());
        request.setAddress(customer.getAddress());
        request.setCity(customer.getCity());
        return request;
    }

    /** The orders of one customer (newest first) and how much the customer has spent. */
    @Transactional(readOnly = true)
    public CustomerOrderHistoryResponse getOrderHistory(Long customerId) {
        getCustomer(customerId);
        List<CustomerOrder> orders = customerOrderRepository.findByCustomerIdOrderByOrderDateDesc(customerId);

        BigDecimal totalSpent = orders.stream()
                .filter(order -> order.getStatus() != OrderStatus.CANCELLED)
                .map(CustomerOrder::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<CustomerOrderResponse> orderResponses = orders.stream()
                .map(order -> new CustomerOrderResponse(
                        order.getId(),
                        order.getOrderNumber(),
                        order.getOrderDate(),
                        order.getStatus(),
                        order.getTotalAmount(),
                        order.getCreatedBy().getFullName()))
                .toList();

        return new CustomerOrderHistoryResponse(orderResponses, orderResponses.size(), totalSpent);
    }

    // ---------- changing ----------

    /** Registers a new customer. Both ADMIN and STAFF can do this. */
    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        checkDuplicates(request, null);
        Customer customer = new Customer();
        applyRequest(customer, request);
        return toResponse(saveCustomer(customer));
    }

    /** Updates a customer. Only ADMIN can do this. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CustomerResponse update(Long id, CustomerRequest request) {
        Customer customer = getCustomer(id);
        checkDuplicates(request, id);
        applyRequest(customer, request);
        return toResponse(saveCustomer(customer));
    }

    // ---------- private helpers ----------

    private Customer getCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id " + id));
    }

    /** Phone and email must be unique. The id (when editing) is the customer being edited. */
    private void checkDuplicates(CustomerRequest request, Long id) {
        String phone = request.getPhone();
        boolean phoneTaken = (id == null)
                ? customerRepository.existsByPhone(phone)
                : customerRepository.existsByPhoneAndIdNot(phone, id);
        if (phoneTaken) {
            throw new DuplicateResourceException("phone",
                    "A customer with phone number " + phone + " already exists");
        }

        String email = request.getEmail();
        if (email != null) {
            boolean emailTaken = (id == null)
                    ? customerRepository.existsByEmailIgnoreCase(email)
                    : customerRepository.existsByEmailIgnoreCaseAndIdNot(email, id);
            if (emailTaken) {
                throw new DuplicateResourceException("email",
                        "A customer with email " + email + " already exists");
            }
        }
    }

    private void applyRequest(Customer customer, CustomerRequest request) {
        customer.setName(request.getName().trim());
        customer.setEmail(request.getEmail());
        customer.setPhone(request.getPhone());
        customer.setAddress(cleanText(request.getAddress()));
        customer.setCity(cleanText(request.getCity()));
    }

    /** The database also has unique rules; this turns its error into our own message. */
    private Customer saveCustomer(Customer customer) {
        try {
            return customerRepository.saveAndFlush(customer);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("phone",
                    "A customer with this phone number or email already exists");
        }
    }

    private String cleanText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(customer.getId(), customer.getName(), customer.getEmail(),
                customer.getPhone(), customer.getAddress(), customer.getCity(), customer.getCreatedAt());
    }
}