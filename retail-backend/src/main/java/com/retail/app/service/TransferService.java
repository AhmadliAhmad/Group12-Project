package com.retail.app.service;

import com.retail.app.dto.TransferRequest;
import com.retail.app.dto.TransferItemRequest;
import com.retail.app.model.*;
import com.retail.app.model.enums.*;
import com.retail.app.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final TransferHeaderRepository transferRepository;
    private final ProductRepository productRepository;
    private final StoreRepository storeRepository;
    private final CashTransactionRepository cashTransactionRepository;
    private final SecurityUtils securityUtils;

    // --- 1. MAL GÖNDƏRMƏ ---
    @Transactional
    public void createTransfer(TransferRequest request) {
        User user = securityUtils.getCurrentUser();
        Store fromStore = user.getStore();

        if (fromStore == null) {
            throw new RuntimeException("Siz heç bir mağazaya təhkim olunmamısınız!");
        }

        Store toStore = storeRepository.findById(request.getToStoreId())
                .orElseThrow(() -> new RuntimeException("Qəbul edən mağaza tapılmadı"));

        if (fromStore.getId().equals(toStore.getId())) {
            throw new RuntimeException("Özünüzə mal göndərə bilməzsiniz!");
        }

        TransferHeader header = new TransferHeader();
        header.setFromStore(fromStore);
        header.setToStore(toStore);
        header.setStatus(TransferStatus.PENDING);

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<TransferDetail> details = new ArrayList<>();

        for (TransferItemRequest item : request.getItems()) {
            Product fromProduct = productRepository.findById(item.getProductId())
                    .orElseThrow(() -> new RuntimeException("Məhsul tapılmadı"));

            if (fromProduct.getStockQuantity() < item.getQuantity()) {
                throw new RuntimeException("Stok çatmır: " + fromProduct.getName());
            }

            fromProduct.setStockQuantity(fromProduct.getStockQuantity() - item.getQuantity());
            productRepository.save(fromProduct);

            TransferDetail detail = new TransferDetail();
            detail.setProduct(fromProduct);
            detail.setQuantity(item.getQuantity());
            detail.setPrice(fromProduct.getPurchasePrice());
            detail.setTransferHeader(header);

            details.add(detail);
            totalAmount = totalAmount.add(detail.getPrice().multiply(new BigDecimal(item.getQuantity())));
        }

        header.setDetails(details);
        header.setTotalAmount(totalAmount);
        transferRepository.save(header);
    }

    // --- 2. GƏLƏN TRANSFERLƏR ---
    public List<TransferHeader> getIncomingTransfers() {
        User user = securityUtils.getCurrentUser();
        Store myStore = user.getStore();

        // Status MÜTLƏQ 'PENDING' OLMALIDIR (Database şəklinizə əsasən)
        return transferRepository.findAllByToStoreIdAndStatus(
                myStore.getId(),
                TransferStatus.PENDING
        );
    }

    // --- 3. TRANSFERİ QƏBUL ETMƏK (Dəyişiklik Burdadır) ---
    @Transactional
    public void acceptTransfer(Long transferId) {
        TransferHeader transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new RuntimeException("Transfer tapılmadı"));

        User user = securityUtils.getCurrentUser();

        if (user.getStore() == null || !user.getStore().getId().equals(transfer.getToStore().getId())) {
            throw new RuntimeException("Bu transferi qəbul etmək səlahiyyətiniz yoxdur!");
        }

        if (transfer.getStatus() != TransferStatus.PENDING) {
            throw new RuntimeException("Bu transfer artıq işlənib!");
        }

        Store toStore = transfer.getToStore();

        for (TransferDetail detail : transfer.getDetails()) {
            Product incomingProduct = detail.getProduct();

            // ✅ DÜZƏLİŞ: Artıq Ada görə (findByNameAndStoreId) axtarırıq
            Optional<Product> existingProduct = productRepository.findByNameAndStoreId(incomingProduct.getName(), toStore.getId());

            if (existingProduct.isPresent()) {
                // Məhsul adı eyni olan varsa, stoku artırırıq
                Product p = existingProduct.get();
                p.setStockQuantity(p.getStockQuantity() + detail.getQuantity());
                productRepository.save(p);
            } else {
                // Yoxdursa, yeni məhsul yaradırıq
                Product newProduct = new Product();
                newProduct.setName(incomingProduct.getName());
                newProduct.setBarcode(incomingProduct.getBarcode());
                newProduct.setStore(toStore);
                newProduct.setStockQuantity(detail.getQuantity());

                newProduct.setPurchasePrice(detail.getPrice());
                newProduct.setSalePrice(incomingProduct.getSalePrice());

                newProduct.setMinStockAlert(incomingProduct.getMinStockAlert());
                newProduct.setReservedQuantity(0);

                productRepository.save(newProduct);
            }
        }

        transfer.setStatus(TransferStatus.APPROVED);
        transferRepository.save(transfer);
    }

    // --- 4. MAĞAZA BORC ÖDƏNİŞİ ---
    @Transactional
    public void payStoreDebt(Long toStoreId, BigDecimal amount) {
        User senderUser = securityUtils.getCurrentUser();
        Store senderStore = senderUser.getStore();

        if (senderStore == null) {
            throw new RuntimeException("Ödəniş etmək üçün mağazanız olmalıdır!");
        }

        Store receiverStore = storeRepository.findById(toStoreId)
                .orElseThrow(() -> new RuntimeException("Alan mağaza tapılmadı"));

        CashTransaction outTx = new CashTransaction();
        outTx.setStore(senderStore);
        outTx.setUser(senderUser);
        outTx.setAmount(amount.negate());
        outTx.setType(TransactionType.EXPENSE);
        outTx.setDescription("Mağaza ödənişi -> " + receiverStore.getName());
        cashTransactionRepository.save(outTx);

        CashTransaction inTx = new CashTransaction();
        inTx.setStore(receiverStore);
        inTx.setUser(null);
        inTx.setAmount(amount);
        inTx.setType(TransactionType.INCOME);
        inTx.setDescription("Mağaza ödənişi <- " + senderStore.getName());
        cashTransactionRepository.save(inTx);
    }



    // ✅ 5. HESABAT (BORC VƏZİYYƏTİ) - TAMAMLANDI
    public BigDecimal getBalanceBetweenStores(Long myStoreId, Long otherStoreId) {
        // 1. O mağazadan mənə gələn və QƏBUL ETDİYİM malların cəmi (Mənim Borcum)
        BigDecimal totalGoodsReceived = transferRepository.calculateTotalTransfers(otherStoreId, myStoreId);

        // 2. Digər mağazanın adını tapırıq (Ödənişləri axtarmaq üçün)
        Store otherStore = storeRepository.findById(otherStoreId).orElseThrow();

        // 3. Mənim o mağazaya etdiyim ödənişlərin cəmi
        BigDecimal totalPaid = cashTransactionRepository.calculateTotalPaymentsToStore(myStoreId, otherStore.getName());

        // 4. Qalıq Borc = Aldığım Mallar - Ödədiyim Pul
        return totalGoodsReceived.subtract(totalPaid);
    }
}