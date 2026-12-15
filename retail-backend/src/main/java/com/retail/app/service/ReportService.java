package com.retail.app.service;

import com.retail.app.dto.ReportDto;
import com.retail.app.dto.SellerPerformanceDto;
import com.retail.app.model.User;
import com.retail.app.model.enums.ExpenseCategory;
import com.retail.app.model.enums.Role;
import com.retail.app.model.enums.TransactionType;
import com.retail.app.repository.CashTransactionRepository;
import com.retail.app.repository.SaleHeaderRepository;
import com.retail.app.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final CashTransactionRepository cashRepository;
    private final SaleHeaderRepository saleRepository;
    private final UserRepository userRepository;
    private final SecurityUtils securityUtils;

    private BigDecimal safeAmount(BigDecimal amount) {
        return amount != null ? amount : BigDecimal.ZERO;
    }

    private BigDecimal safeAbs(BigDecimal amount) {
        return amount != null ? amount.abs() : BigDecimal.ZERO;
    }

    public ReportDto getReport(LocalDate start, LocalDate end, Long requestStoreId) {
        User user = securityUtils.getCurrentUser();
        Long targetStoreId;

        if (user.getRole() == Role.ADMIN) {
            targetStoreId = (requestStoreId != null) ? requestStoreId : 1L;
        } else {
            if (user.getStore() == null) throw new RuntimeException("İstifadəçinin mağazası yoxdur!");
            targetStoreId = user.getStore().getId();
        }

        LocalDateTime startDate = start.atStartOfDay();
        LocalDateTime endDate = end.atTime(LocalTime.MAX);

        ReportDto report = new ReportDto();

        // ==========================================
        // 1. KASSA MƏDAXİLİ (Gəlir) - ✅ DOUBLE COUNTİNG (İkiqat hesablama) SİLİNDİ
        // ==========================================
        BigDecimal saleCash = safeAmount(cashRepository.sumAmountByTypeAndDate(TransactionType.SALE_CASH, startDate, endDate, targetStoreId));
        BigDecimal behCash = safeAmount(cashRepository.sumAmountByTypeAndDate(TransactionType.BEH_IN, startDate, endDate, targetStoreId));
        BigDecimal salesIncome = saleCash.add(behCash);
        report.setIncomeFromSales(salesIncome);

        // Kassaya edilən bütün mədaxillər (Borc ödənişləri də bunun içinə daxildir)
        BigDecimal cashIncome = safeAmount(cashRepository.sumAmountByTypeAndDate(TransactionType.INCOME, startDate, endDate, targetStoreId));

        // Sırf UI-da göstərmək üçün borcu ayrıca çəkirik, amma Yekun Məbləğə ikinci dəfə QATMIRIQ
        BigDecimal debtIncome = safeAmount(cashRepository.sumDebtPaymentsByDate(startDate, endDate, targetStoreId));
        report.setIncomeFromDebt(debtIncome);

        // ✅ DÜZƏLİŞ BURADADIR: debtIncome artıq cashIncome-un içində olduğu üçün təkrar toplanmır.
        report.setTotalIncome(salesIncome.add(cashIncome));


        // ==========================================
        // 2. KASSA MƏXARİCİ (Çıxış)
        // ==========================================
        BigDecimal expenseFixed = safeAbs(cashRepository.sumExpenseByCategoryAndDate(ExpenseCategory.FIXED, startDate, endDate, targetStoreId));
        BigDecimal expenseVariable = safeAbs(cashRepository.sumExpenseByCategoryAndDate(ExpenseCategory.VARIABLE, startDate, endDate, targetStoreId));
        BigDecimal expenseCompany = safeAbs(cashRepository.sumExpenseByCategoryAndDate(ExpenseCategory.CREDIT, startDate, endDate, targetStoreId));
        BigDecimal expenseRefund = safeAbs(cashRepository.sumRefundsByDate(startDate, endDate, targetStoreId));
        BigDecimal expenseCompanyPayment = safeAbs(cashRepository.sumExpenseByCategoryAndDate(ExpenseCategory.COMPANY_PAYMENT, startDate, endDate, targetStoreId));

        report.setExpenseFixed(expenseFixed);
        report.setExpenseVariable(expenseVariable);
        report.setExpenseCompany(expenseCompany);
        report.setExpenseRefund(expenseRefund);
        report.setExpenseCompanyPayment(expenseCompanyPayment);

        BigDecimal totalExpense = expenseFixed
                .add(expenseVariable)
                .add(expenseCompany)
                .add(expenseRefund)
                .add(expenseCompanyPayment);

        report.setTotalExpense(totalExpense);


        // ==========================================
        // 3. XALİS KASSA QALIĞI
        // ==========================================
        report.setNetProfit(report.getTotalIncome().subtract(totalExpense));


        // ==========================================
        // 4. SATIŞ MƏNFƏƏTİ (XEYİR) ANALİZİ
        // ==========================================
        BigDecimal turnover = safeAmount(saleRepository.sumTotalSalesByDate(startDate, endDate, targetStoreId));
        report.setTotalSalesTurnover(turnover);

        BigDecimal cost = safeAmount(saleRepository.sumCostOfGoodsByDate(startDate, endDate, targetStoreId));
        report.setTotalCostOfGoods(cost);

        report.setGrossProfit(turnover.subtract(cost));


        // ==========================================
        // 5. SATICI PERFORMANSI
        // ==========================================
        List<SellerPerformanceDto> performanceList = new ArrayList<>();
        List<User> storeEmployees = userRepository.findAllByStoreId(targetStoreId);

        for (User employee : storeEmployees) {
            SellerPerformanceDto dto = new SellerPerformanceDto();
            dto.setFullName(employee.getFullName());

            BigDecimal userSales = safeAmount(saleRepository.sumTotalSalesByUser(startDate, endDate, employee.getId()));
            dto.setTotalSales(userSales);

            BigDecimal userCost = safeAmount(saleRepository.sumCostByUser(startDate, endDate, employee.getId()));
            dto.setTotalCost(userCost);

            BigDecimal userGrossProfit = userSales.subtract(userCost);
            dto.setGrossProfit(userGrossProfit);

            BigDecimal refundProfit = safeAmount(saleRepository.sumRefundProfitByUser(startDate, endDate, employee.getId()));
            dto.setRefundedProfit(refundProfit);

            BigDecimal userExpenses = safeAbs(cashRepository.sumExpenseByUser(startDate, endDate, employee.getId()));
            dto.setPersonalExpenses(userExpenses);

            BigDecimal finalNetProfit = userGrossProfit
                    .subtract(refundProfit)
                    .subtract(userExpenses);

            dto.setNetProfit(finalNetProfit);

            if (userSales.compareTo(BigDecimal.ZERO) > 0 ||
                    userExpenses.compareTo(BigDecimal.ZERO) > 0 ||
                    refundProfit.compareTo(BigDecimal.ZERO) > 0) {
                performanceList.add(dto);
            }
        }
        report.setSellerPerformances(performanceList);

        return report;
    }
}