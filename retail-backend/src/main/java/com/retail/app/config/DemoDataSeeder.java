package com.retail.app.config;

import com.retail.app.dto.CompleteReservationRequest;
import com.retail.app.dto.ProductRequest;
import com.retail.app.dto.PurchaseItemRequest;
import com.retail.app.dto.PurchaseRequest;
import com.retail.app.dto.ReturnItemRequest;
import com.retail.app.dto.ReturnRequest;
import com.retail.app.dto.SaleItemRequest;
import com.retail.app.dto.SaleRequest;
import com.retail.app.dto.TransactionRequest;
import com.retail.app.dto.TransferItemRequest;
import com.retail.app.dto.TransferRequest;
import com.retail.app.model.Company;
import com.retail.app.model.Customer;
import com.retail.app.model.Product;
import com.retail.app.model.SaleHeader;
import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.model.enums.ExpenseCategory;
import com.retail.app.model.enums.PaymentType;
import com.retail.app.model.enums.Role;
import com.retail.app.model.enums.SaleStatus;
import com.retail.app.model.enums.TransactionType;
import com.retail.app.repository.CustomerRepository;
import com.retail.app.repository.ProductRepository;
import com.retail.app.repository.SaleHeaderRepository;
import com.retail.app.repository.StoreRepository;
import com.retail.app.repository.UserRepository;
import com.retail.app.service.CompanyService;
import com.retail.app.service.CustomerService;
import com.retail.app.service.FinanceService;
import com.retail.app.service.ProductService;
import com.retail.app.service.PurchaseService;
import com.retail.app.service.SafeService;
import com.retail.app.service.SaleService;
import com.retail.app.service.TransferService;
import com.retail.app.service.UserService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Lokal development üçün demo məlumatlar.
 *
 * Yalnız app.demo-data=true olanda (DEMO_DATA=true) və baza boş olanda (heç bir məhsul/satış yoxdursa)
 * bir dəfə işləyir. Bütün əməliyyatlar real servislər vasitəsilə edilir ki, stok, kassa və borclar
 * tətbiqin öz məntiqi ilə uyğun olsun. Sonra tarixlər son 30 günə paylanır ki, hesabatlar dolu görünsün.
 */
@Component
@ConditionalOnProperty(name = "app.demo-data", havingValue = "true")
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    /** Bütün demo işçilərin şifrəsi. */
    public static final String DEMO_PASSWORD = "demo123";

    /** Tarixi dəyişdiriləcək cədvəllər və onların tarix sütunları. */
    private static final Map<String, String[]> DATED_TABLES = new LinkedHashMap<>();

    static {
        DATED_TABLES.put("sale_headers", new String[]{"\"date\""});
        DATED_TABLES.put("purchase_headers", new String[]{"purchase_date"});
        DATED_TABLES.put("transfer_headers", new String[]{"\"date\""});
        DATED_TABLES.put("cash_transactions", new String[]{"transaction_date"});
        DATED_TABLES.put("safe_transactions", new String[]{"transaction_date"});
        DATED_TABLES.put("products", new String[]{"created_at", "updated_at"});
    }

    private final StoreRepository storeRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final SaleHeaderRepository saleHeaderRepository;
    private final CustomerRepository customerRepository;
    private final UserService userService;
    private final CompanyService companyService;
    private final CustomerService customerService;
    private final ProductService productService;
    private final PurchaseService purchaseService;
    private final SaleService saleService;
    private final FinanceService financeService;
    private final TransferService transferService;
    private final SafeService safeService;
    private final JdbcTemplate jdbc;

    private final Random random = new Random(2026);
    private LocalDate today;

    private record ProductDef(String name, String barcode, String buyPrice, String salePrice, int minStockAlert) {
    }

    @Override
    public void run(ApplicationArguments args) {
        if (productRepository.count() > 0 || saleHeaderRepository.count() > 0) {
            log.info("Demo data: baza boş deyil, demo məlumatlar əlavə edilmir.");
            return;
        }
        log.info("Demo data: demo məlumatlar əlavə edilir...");
        today = LocalDate.now();
        try {
            seed();
            log.info("Demo data: hazırdır. Demo işçilərin şifrəsi: {}", DEMO_PASSWORD);
        } catch (Exception e) {
            log.error("Demo data: əlavə edilərkən xəta baş verdi", e);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void seed() {
        // ---------- MAĞAZALAR VƏ İŞÇİLƏR ----------
        User admin = userRepository.findByUsername("admin")
                .orElseThrow(() -> new IllegalStateException("admin istifadəçisi tapılmadı"));
        Store main = admin.getStore() != null ? admin.getStore() : storeRepository.findAll().get(0);
        Store yasamal = store("Yasamal Filialı", "Yasamal r., Şərifzadə küç. 12", "012 555 11 22");
        Store nerimanov = store("Nərimanov Filialı", "Nərimanov r., Təbriz küç. 45", "012 555 33 44");

        User manager = user("menecer", "Rəşad Məmmədov", Role.MANAGER, main);
        User seller1 = user("satici1", "Aysel Hüseynova", Role.SELLER, main);
        User seller2 = user("satici2", "Elvin Quliyev", Role.SELLER, main);
        User mudur = user("mudur", "Nigar Əliyeva", Role.MUDUR, yasamal);
        User seller3 = user("satici3", "Tural Həsənov", Role.SELLER, yasamal);
        User seller4 = user("satici4", "Leyla Kərimova", Role.SELLER, nerimanov);

        // ---------- TƏCHİZATÇI ŞİRKƏTLƏR ----------
        Company santex = company(admin, "Santex Market MMC", "050 210 10 10", "Unitaz, lavabo və sərf materialları", main);
        Company aqua = company(admin, "AquaLine Distribyutor", "055 320 20 20", "Smesitel, duş kabin və vannalar", main);
        Company keramika = company(admin, "Keramika Plus", "070 430 30 30", "Hamam mebeli və güzgülər", main);
        Company bakuSantex = company(admin, "Bakı Santexnika MMC", "051 540 40 40", "Filialın əsas təchizatçısı", yasamal);
        Company termo = company(admin, "TermoServis MMC", "077 650 50 50", "Su qızdırıcıları və servis", nerimanov);

        // ---------- MÜŞTƏRİLƏR ----------
        List<Customer> mainCustomers = List.of(
                customer(admin, "Kamran Səfərov", "+994501112233", main),
                customer(admin, "Günay Abbasova", "+994552223344", main),
                customer(admin, "Orxan Nəsibov", "+994703334455", main),
                customer(admin, "Səbinə Rzayeva", "+994514445566", main),
                customer(admin, "Fərid Babayev", "+994775556677", main),
                customer(admin, "Ülvi Cəfərov", "+994506667788", main));
        List<Customer> yasamalCustomers = List.of(
                customer(admin, "Nərmin Qasımova", "+994507778899", yasamal),
                customer(admin, "Rauf İsmayılov", "+994558889900", yasamal),
                customer(admin, "Lalə Musayeva", "+994709990011", yasamal));
        List<Customer> nerimanovCustomers = List.of(
                customer(admin, "Elnur Vəliyev", "+994501230000", nerimanov),
                customer(admin, "Aynur Hacıyeva", "+994551240000", nerimanov));

        // ---------- KASSA: BAŞLANĞIC QALIQ ----------
        cash(30, 9, 0, admin, TransactionType.INCOME, "5000", "Kassaya başlanğıc qalıq", null, main, null);
        cash(30, 9, 5, admin, TransactionType.INCOME, "5000", "Kassaya başlanğıc qalıq", null, yasamal, null);
        cash(30, 9, 10, admin, TransactionType.INCOME, "3000", "Kassaya başlanğıc qalıq", null, nerimanov, null);

        // ---------- MƏHSULLAR ----------
        Map<String, Product> mp = products(30, manager, List.of(
                new ProductDef("Asma unitaz, ağ (rimless)", "4820000000011", "180", "289", 3),
                new ProductDef("Lavabo 60 sm, keramika", "4820000000028", "65", "115", 4),
                new ProductDef("Lavabo smesiteli, xrom", "4820000000035", "48", "89", 5),
                new ProductDef("Vanna smesiteli, termostatlı", "4820000000042", "140", "239", 3),
                new ProductDef("Duş kabin 90x90 sm", "4820000000059", "420", "649", 2),
                new ProductDef("Akril vanna 170x75 sm", "4820000000066", "310", "499", 2),
                new ProductDef("Hamam mebeli 80 sm, ağ", "4820000000073", "260", "419", 2),
                new ProductDef("LED güzgü 60x80 sm", "4820000000080", "95", "169", 3),
                new ProductDef("Su qızdırıcı 80 L", "4820000000097", "230", "359", 2),
                new ProductDef("Tropik duş dəsti", "4820000000103", "120", "199", 3),
                new ProductDef("Silikon germetik, şəffaf", "4820000000110", "4.50", "8.90", 20),
                new ProductDef("Elastik şlanq 50 sm", "4820000000127", "3.20", "6.50", 30)));
        Map<String, Product> yp = products(30, mudur, List.of(
                new ProductDef("Asma unitaz, ağ (rimless)", "4820000000011", "182", "295", 2),
                new ProductDef("Lavabo 60 sm, keramika", "4820000000028", "66", "119", 3),
                new ProductDef("Lavabo smesiteli, xrom", "4820000000035", "49", "92", 4),
                new ProductDef("Tropik duş dəsti", "4820000000103", "121", "205", 2),
                new ProductDef("Silikon germetik, şəffaf", "4820000000110", "4.60", "9.20", 15),
                new ProductDef("Elastik şlanq 50 sm", "4820000000127", "3.30", "6.90", 20)));
        Map<String, Product> np = products(30, seller4, List.of(
                new ProductDef("Su qızdırıcı 80 L", "4820000000097", "232", "365", 2),
                new ProductDef("Su qızdırıcı 50 L", "4820000000134", "185", "289", 2),
                new ProductDef("Lavabo smesiteli, xrom", "4820000000035", "49", "92", 3),
                new ProductDef("Elastik şlanq 50 sm", "4820000000127", "3.30", "6.90", 20)));

        // ---------- MAL ALIŞLARI ----------
        purchase(28, 11, 0, manager, santex, PaymentType.CASH, mp, new Object[][]{
                {"Asma unitaz, ağ (rimless)", 10, "180"}, {"Lavabo 60 sm, keramika", 15, "65"},
                {"Lavabo smesiteli, xrom", 20, "48"}, {"Silikon germetik, şəffaf", 60, "4.50"},
                {"Elastik şlanq 50 sm", 80, "3.20"}});
        purchase(27, 12, 30, mudur, bakuSantex, PaymentType.CASH, yp, new Object[][]{
                {"Asma unitaz, ağ (rimless)", 6, "182"}, {"Lavabo 60 sm, keramika", 8, "66"},
                {"Lavabo smesiteli, xrom", 10, "49"}, {"Tropik duş dəsti", 4, "121"},
                {"Silikon germetik, şəffaf", 30, "4.60"}, {"Elastik şlanq 50 sm", 40, "3.30"}});
        purchase(26, 12, 0, manager, aqua, PaymentType.CREDIT, mp, new Object[][]{
                {"Vanna smesiteli, termostatlı", 10, "140"}, {"Duş kabin 90x90 sm", 6, "420"},
                {"Akril vanna 170x75 sm", 5, "310"}, {"Tropik duş dəsti", 8, "120"}});
        purchase(26, 14, 0, seller4, termo, PaymentType.CASH, np, new Object[][]{
                {"Su qızdırıcı 80 L", 4, "232"}, {"Su qızdırıcı 50 L", 5, "185"},
                {"Lavabo smesiteli, xrom", 8, "49"}, {"Elastik şlanq 50 sm", 30, "3.30"}});
        purchase(25, 15, 0, manager, keramika, PaymentType.CREDIT, mp, new Object[][]{
                {"Hamam mebeli 80 sm, ağ", 6, "260"}, {"LED güzgü 60x80 sm", 10, "95"},
                {"Su qızdırıcı 80 L", 6, "230"}});
        purchase(12, 10, 30, manager, keramika, PaymentType.CREDIT, mp, new Object[][]{
                {"LED güzgü 60x80 sm", 6, "99"}, {"Hamam mebeli 80 sm, ağ", 3, "265"}});
        purchase(10, 11, 0, mudur, bakuSantex, PaymentType.CREDIT, yp, new Object[][]{
                {"Asma unitaz, ağ (rimless)", 4, "185"}, {"Tropik duş dəsti", 3, "123"}});
        purchase(3, 9, 30, manager, santex, PaymentType.CASH, mp, new Object[][]{
                {"Asma unitaz, ağ (rimless)", 5, "184"}, {"Lavabo 60 sm, keramika", 6, "67"},
                {"Silikon germetik, şəffaf", 40, "4.70"}});

        // ---------- KASSA XƏRCLƏRİ ----------
        cash(29, 10, 0, manager, TransactionType.EXPENSE, "1200", "Mağaza kirayəsi (aylıq)", ExpenseCategory.FIXED, main, null);
        cash(29, 10, 30, mudur, TransactionType.EXPENSE, "800", "Mağaza kirayəsi (aylıq)", ExpenseCategory.FIXED, yasamal, null);
        cash(14, 17, 0, manager, TransactionType.EXPENSE, "145.60", "Elektrik enerjisi", ExpenseCategory.VARIABLE, main, null);
        cash(14, 17, 10, manager, TransactionType.EXPENSE, "38.20", "Su və kanalizasiya", ExpenseCategory.VARIABLE, main, null);
        cash(11, 13, 0, mudur, TransactionType.EXPENSE, "64.80", "Elektrik enerjisi", ExpenseCategory.VARIABLE, yasamal, null);
        cash(8, 16, 0, manager, TransactionType.EXPENSE, "60", "Çatdırılma (taksi / yük maşını)", ExpenseCategory.VARIABLE, main, null);
        cash(6, 12, 0, admin, TransactionType.EXPENSE, "25", "Satıcı üçün nahar", ExpenseCategory.VARIABLE, main, seller1);
        cash(5, 18, 0, manager, TransactionType.INCOME, "40", "Köhnə qutuların satışı", null, main, null);
        cash(1, 18, 0, manager, TransactionType.EXPENSE, "2400", "İşçi maaşları", ExpenseCategory.FIXED, main, null);
        cash(1, 18, 30, mudur, TransactionType.EXPENSE, "1100", "İşçi maaşları", ExpenseCategory.FIXED, yasamal, null);

        // ---------- TRANSFERLƏR ----------
        Long acceptedId = transfer(18, 10, 0, manager, yasamal, mp, new Object[][]{
                {"Duş kabin 90x90 sm", 2}, {"LED güzgü 60x80 sm", 3}, {"Silikon germetik, şəffaf", 10}});
        if (acceptedId != null) {
            onRun(17, 11, 0, mudur, () -> transferService.acceptTransfer(acceptedId));
        }
        onRun(9, 16, 0, mudur, () -> transferService.payStoreDebt(main.getId(), new BigDecimal("500")));

        // ---------- ŞİRKƏTLƏRƏ ÖDƏNİŞ ----------
        onRun(20, 15, 0, manager, () -> companyService.payToCompany(aqua.getId(), new BigDecimal("1500")));
        onRun(7, 15, 0, manager, () -> companyService.payToCompany(keramika.getId(), new BigDecimal("800")));
        onRun(4, 14, 0, mudur, () -> companyService.payToCompany(bakuSantex.getId(), new BigDecimal("300")));

        // ---------- SATIŞLAR ----------
        for (int day = 24; day >= 0; day--) {
            int count = day == 0 ? 3 : random.nextInt(3);
            for (int i = 0; i < count; i++) {
                randomSale(day, random.nextBoolean() ? seller1 : seller2, mp, mainCustomers);
            }
            if (day % 3 == 0) {
                randomSale(day, seller3, yp, yasamalCustomers);
            }
            if (day % 4 == 0) {
                randomSale(day, seller4, np, nerimanovCustomers);
            }

            // Günə bağlı xüsusi əməliyyatlar
            if (day == 15) {
                payCustomerDebt(15, manager, mainCustomers, "120");
            }
            if (day == 6) {
                returnSale(6, seller1, main, PaymentType.CASH);
            }
            if (day == 5) {
                payCustomerDebt(5, manager, mainCustomers, "200");
            }
            if (day == 4) {
                completeOldestReservation(4, seller1, main);
            }
            if (day == 2) {
                returnSale(2, seller2, main, PaymentType.CREDIT);
            }
        }

        // Açıq qalan beh (rezerv) və yolda olan transferlər
        sale(1, 12, 15, seller2, mainCustomers.get(2), SaleStatus.RESERVED, PaymentType.CASH, "150",
                "Beh: müştəri gələn həftə götürəcək", mp, new Object[][]{{"Akril vanna 170x75 sm", 1}, {"Vanna smesiteli, termostatlı", 1}});
        sale(0, 11, 40, seller3, yasamalCustomers.get(0), SaleStatus.RESERVED, PaymentType.CASH, "60",
                "Beh", yp, new Object[][]{{"Tropik duş dəsti", 1}});
        transfer(2, 12, 0, manager, nerimanov, mp, new Object[][]{
                {"Asma unitaz, ağ (rimless)", 2}, {"Lavabo 60 sm, keramika", 3}});
        transfer(1, 10, 0, mudur, main, yp, new Object[][]{{"Elastik şlanq 50 sm", 10}});

        // ---------- ADMIN KASSASI ----------
        // Satışlardan sonra edilir ki, kassada kifayət qədər pul olsun (tarixlər yenə də keçmişə yazılır)
        onRun(10, 19, 0, manager, () -> safeService.transferFromCash(new BigDecimal("2000"), main.getId()));
        onRun(8, 19, 0, mudur, () -> safeService.transferFromCash(new BigDecimal("600"), yasamal.getId()));
        onRun(6, 11, 0, admin, () -> safeService.payCompany(aqua.getId(), new BigDecimal("1200"), main.getId()));
        onRun(3, 12, 0, mudur, () -> safeService.payCompany(bakuSantex.getId(), new BigDecimal("250"), yasamal.getId()));
    }

    // =====================================================================
    // Köməkçi metodlar
    // =====================================================================

    private Store store(String name, String address, String phone) {
        return storeRepository.findAll().stream()
                .filter(s -> s.getName().equals(name))
                .findFirst()
                .orElseGet(() -> {
                    Store s = new Store();
                    s.setName(name);
                    s.setAddress(address);
                    s.setPhone(phone);
                    return storeRepository.save(s);
                });
    }

    private User user(String username, String fullName, Role role, Store store) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            User u = new User();
            u.setUsername(username);
            u.setFullName(fullName);
            u.setPassword(DEMO_PASSWORD); // UserService şifrəni kodlaşdırır
            u.setRole(role);
            u.setStore(store);
            return userService.createUser(u);
        });
    }

    private Company company(User actor, String name, String phone, String description, Store store) {
        Company c = new Company();
        c.setName(name);
        c.setPhone(phone);
        c.setDescription(description);
        c.setStore(store);
        return as(actor, () -> companyService.createCompany(c));
    }

    private Customer customer(User actor, String fullName, String phone, Store store) {
        Customer c = new Customer();
        c.setFullName(fullName);
        c.setPhoneNumber(phone);
        c.setStore(store);
        return as(actor, () -> customerService.createCustomer(c));
    }

    private Map<String, Product> products(int daysAgo, User actor, List<ProductDef> defs) {
        Map<String, Product> result = new LinkedHashMap<>();
        for (ProductDef def : defs) {
            ProductRequest request = new ProductRequest();
            request.setName(def.name());
            request.setBarcode(def.barcode());
            request.setPurchasePrice(new BigDecimal(def.buyPrice()));
            request.setSalePrice(new BigDecimal(def.salePrice()));
            request.setStockQuantity(0);
            Product product = on(daysAgo, 9, 30, actor, () -> productService.createProduct(request));
            product.setMinStockAlert(def.minStockAlert());
            product.setReservedQuantity(0);
            result.put(def.name(), productRepository.save(product));
        }
        return result;
    }

    private void purchase(int daysAgo, int hour, int minute, User actor, Company company, PaymentType paymentType,
                          Map<String, Product> products, Object[][] items) {
        PurchaseRequest request = new PurchaseRequest();
        request.setCompanyId(company.getId());
        request.setPaymentType(paymentType);
        List<PurchaseItemRequest> list = new ArrayList<>();
        for (Object[] item : items) {
            PurchaseItemRequest pi = new PurchaseItemRequest();
            pi.setProductId(products.get((String) item[0]).getId());
            pi.setQuantity((Integer) item[1]);
            pi.setPurchasePrice(new BigDecimal((String) item[2]));
            list.add(pi);
        }
        request.setItems(list);
        on(daysAgo, hour, minute, actor, () -> purchaseService.createPurchase(request));
    }

    private void cash(int daysAgo, int hour, int minute, User actor, TransactionType type, String amount,
                      String description, ExpenseCategory category, Store store, User seller) {
        TransactionRequest request = new TransactionRequest();
        request.setType(type);
        request.setAmount(new BigDecimal(amount));
        request.setDescription(description);
        request.setExpenseCategory(category);
        request.setStoreId(store.getId());
        if (seller != null) {
            request.setSellerId(seller.getId());
        }
        on(daysAgo, hour, minute, actor, () -> financeService.createTransaction(request));
    }

    /** Transfer yaradır (stokdan artıq göndərmir) və yeni transferin ID-sini qaytarır. */
    private Long transfer(int daysAgo, int hour, int minute, User actor, Store toStore,
                          Map<String, Product> products, Object[][] items) {
        TransferRequest request = new TransferRequest();
        request.setToStoreId(toStore.getId());
        List<TransferItemRequest> list = new ArrayList<>();
        for (Object[] item : items) {
            Product p = productRepository.findById(products.get((String) item[0]).getId()).orElseThrow();
            int free = p.getStockQuantity() - (p.getReservedQuantity() == null ? 0 : p.getReservedQuantity());
            int quantity = Math.min((Integer) item[1], free);
            if (quantity <= 0) {
                continue;
            }
            TransferItemRequest ti = new TransferItemRequest();
            ti.setProductId(p.getId());
            ti.setQuantity(quantity);
            list.add(ti);
        }
        if (list.isEmpty()) {
            return null;
        }
        request.setItems(list);
        onRun(daysAgo, hour, minute, actor, () -> transferService.createTransfer(request));
        return jdbc.queryForObject("SELECT MAX(id) FROM transfer_headers", Long.class);
    }

    private SaleHeader sale(int daysAgo, int hour, int minute, User seller, Customer customer, SaleStatus status,
                            PaymentType paymentType, String paidAmount, String description,
                            Map<String, Product> products, Object[][] items) {
        List<SaleItemRequest> list = new ArrayList<>();
        for (Object[] item : items) {
            Product p = productRepository.findById(products.get((String) item[0]).getId()).orElseThrow();
            list.add(saleItem(p, (Integer) item[1], p.getSalePrice()));
        }
        return sale(daysAgo, hour, minute, seller, customer, status, paymentType,
                paidAmount == null ? null : new BigDecimal(paidAmount), description, list);
    }

    private SaleHeader sale(int daysAgo, int hour, int minute, User seller, Customer customer, SaleStatus status,
                            PaymentType paymentType, BigDecimal paidAmount, String description,
                            List<SaleItemRequest> items) {
        SaleRequest request = new SaleRequest();
        request.setCustomerId(customer != null ? customer.getId() : null);
        request.setStatus(status);
        request.setPaymentType(paymentType);
        request.setPaidAmount(paidAmount);
        request.setDescription(description);
        request.setItems(items);
        return on(daysAgo, hour, minute, seller, () -> saleService.processSale(request));
    }

    private SaleItemRequest saleItem(Product product, int quantity, BigDecimal price) {
        SaleItemRequest item = new SaleItemRequest();
        item.setProductId(product.getId());
        item.setQuantity(quantity);
        item.setManualPrice(price);
        return item;
    }

    /** Stokda olan 1-3 məhsuldan təsadüfi satış (nağd, nisyə və ya beh). */
    private void randomSale(int daysAgo, User seller, Map<String, Product> products, List<Customer> customers) {
        List<Product> available = new ArrayList<>();
        for (Product p : products.values()) {
            Product fresh = productRepository.findById(p.getId()).orElseThrow();
            int free = fresh.getStockQuantity() - (fresh.getReservedQuantity() == null ? 0 : fresh.getReservedQuantity());
            if (free >= 3) {
                available.add(fresh);
            }
        }
        if (available.isEmpty()) {
            return;
        }

        int lines = 1 + random.nextInt(Math.min(3, available.size()));
        List<SaleItemRequest> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < lines; i++) {
            Product p = available.remove(random.nextInt(available.size()));
            boolean cheap = p.getSalePrice().compareTo(new BigDecimal("20")) < 0;
            int qty = cheap ? 2 + random.nextInt(6) : 1 + random.nextInt(2);
            qty = Math.min(qty, p.getStockQuantity() - (p.getReservedQuantity() == null ? 0 : p.getReservedQuantity()));
            BigDecimal price = p.getSalePrice();
            if (!cheap && random.nextInt(4) == 0) { // bəzən 5% endirim
                price = price.multiply(new BigDecimal("0.95")).setScale(0, RoundingMode.HALF_UP);
            }
            items.add(saleItem(p, qty, price));
            total = total.add(price.multiply(BigDecimal.valueOf(qty)));
        }

        int hour = 10 + random.nextInt(9);
        int minute = random.nextInt(60);
        Customer customer = customers.get(random.nextInt(customers.size()));
        int kind = random.nextInt(100);

        if (kind < 60) {
            sale(daysAgo, hour, minute, seller, random.nextInt(3) == 0 ? customer : null,
                    SaleStatus.COMPLETED, PaymentType.CASH, null, null, items);
        } else if (kind < 87) {
            BigDecimal paid = total.multiply(BigDecimal.valueOf(random.nextInt(4) * 15L))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN);
            sale(daysAgo, hour, minute, seller, customer, SaleStatus.COMPLETED, PaymentType.CREDIT, paid,
                    "Nisyə satış", items);
        } else {
            BigDecimal deposit = total.multiply(new BigDecimal("0.20")).setScale(0, RoundingMode.DOWN);
            sale(daysAgo, hour, minute, seller, customer, SaleStatus.RESERVED, PaymentType.CASH, deposit,
                    "Beh", items);
        }
    }

    private void payCustomerDebt(int daysAgo, User actor, List<Customer> customers, String maxAmount) {
        customers.stream()
                .map(c -> customerRepository.findById(c.getId()).orElseThrow())
                .filter(c -> c.getCurrentDebt().compareTo(BigDecimal.ZERO) > 0)
                .max(Comparator.comparing(Customer::getCurrentDebt))
                .ifPresent(c -> {
                    BigDecimal amount = c.getCurrentDebt().min(new BigDecimal(maxAmount));
                    onRun(daysAgo, 16, 30, actor, () -> customerService.payDebt(c.getId(), amount));
                });
    }

    /** Mağazanın ilk tamamlanmış satışından 1 ədəd qaytarma edir. */
    private void returnSale(int daysAgo, User seller, Store store, PaymentType paymentType) {
        saleHeaderRepository.findAllByStoreId(store.getId()).stream()
                .filter(s -> s.getStatus() == SaleStatus.COMPLETED && s.getPaymentType() == paymentType)
                .filter(s -> paymentType != PaymentType.CREDIT || s.getCustomer() != null)
                .filter(s -> !s.getDetails().isEmpty())
                .min(Comparator.comparing(SaleHeader::getId))
                .ifPresent(original -> {
                    var detail = original.getDetails().get(0);
                    ReturnItemRequest item = new ReturnItemRequest();
                    item.setProductId(detail.getProduct().getId());
                    item.setQuantity(1);
                    item.setPrice(detail.getSellPrice());
                    ReturnRequest request = new ReturnRequest();
                    request.setOriginalReceiptCode(original.getReceiptCode());
                    request.setPaymentType(paymentType);
                    request.setItems(List.of(item));
                    on(daysAgo, 17, 45, seller, () -> saleService.processReturn(request));
                });
    }

    private void completeOldestReservation(int daysAgo, User seller, Store store) {
        saleHeaderRepository.findAllByStoreId(store.getId()).stream()
                .filter(s -> s.getStatus() == SaleStatus.RESERVED)
                .min(Comparator.comparing(SaleHeader::getId))
                .ifPresent(reserved -> {
                    CompleteReservationRequest request = new CompleteReservationRequest();
                    request.setSaleId(reserved.getId());
                    request.setPaymentType(PaymentType.CASH);
                    // Satışın öz tarixi dəyişməsin deyə yalnız yeni kassa yazısı bu günə düşür
                    on(daysAgo, 13, 20, seller, () -> saleService.completeReservation(request));
                });
    }

    // ---------- istifadəçi adından və müəyyən tarixdə icra ----------

    /** Əməliyyatı göstərilən işçinin adından, "daysAgo" gün əvvəl, saat hour:minute-da edilmiş kimi icra edir. */
    private <T> T on(int daysAgo, int hour, int minute, User actor, Supplier<T> action) {
        Map<String, Long> before = maxIds();
        T result = as(actor, action);
        Timestamp when = Timestamp.valueOf(LocalDateTime.of(today.minusDays(daysAgo), java.time.LocalTime.of(hour, minute)));
        DATED_TABLES.forEach((table, columns) -> {
            for (String column : columns) {
                jdbc.update("UPDATE " + table + " SET " + column + " = ? WHERE id > ?", when, before.get(table));
            }
        });
        return result;
    }

    private void onRun(int daysAgo, int hour, int minute, User actor, Runnable action) {
        on(daysAgo, hour, minute, actor, () -> {
            action.run();
            return null;
        });
    }

    private Map<String, Long> maxIds() {
        Map<String, Long> ids = new LinkedHashMap<>();
        for (String table : DATED_TABLES.keySet()) {
            Long max = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM " + table, Long.class);
            ids.put(table, max);
        }
        return ids;
    }

    private <T> T as(User actor, Supplier<T> action) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                actor.getUsername(), null, actor.getAuthorities()));
        SecurityContextHolder.setContext(context);
        try {
            return action.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
