import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
    Alert,
    Badge,
    Button,
    Card,
    Col,
    Container,
    Form,
    InputGroup,
    ProgressBar,
    Row,
    Spinner,
    Table
} from 'react-bootstrap';
import {
    FaArrowDown,
    FaArrowUp,
    FaBuilding,
    FaCalendarAlt,
    FaChartPie,
    FaFileInvoiceDollar,
    FaMoneyBillWave,
    FaStoreAlt,
    FaSyncAlt,
    FaUsers,
    FaWallet
} from 'react-icons/fa';

import { getCurrentUser } from '../api/authService';
import { getAllTransactions } from '../api/financeService';
import { getAllSales } from '../api/saleService';
import { getAllStores } from '../api/storeService';
import { formatCurrency } from '../utils/currency';

const incomeLabels = {
    sales: 'Satışlardan mədaxil',
    debt: 'Borc ödənişləri'
};

const expenseLabels = {
    companyPayment: 'Şirkət ödənişləri',
    variable: 'Dəyişkən xərc',
    fixed: 'Sabit xərc',
    credit: 'Nisyə',
    refund: 'Vozvrat',
    cashTransfer: 'Kassa transferi',
    other: 'Digər məxaric'
};

const categoryBadgeMap = {
    companyPayment: 'primary',
    variable: 'info',
    fixed: 'secondary',
    credit: 'warning',
    refund: 'danger',
    cashTransfer: 'dark',
    other: 'light'
};

const normalizeList = (data) => {
    if (Array.isArray(data)) return data;
    if (Array.isArray(data?.data)) return data.data;
    return [];
};

const toNumber = (value) => {
    const parsed = Number(value);
    return Number.isFinite(parsed) ? parsed : 0;
};

const getTransactionDate = (transaction) => (
    transaction.date || transaction.createdAt || transaction.transactionDate || null
);

const isInDateRange = (transaction, startDate, endDate) => {
    const rawDate = getTransactionDate(transaction);
    if (!rawDate) return false;

    const transactionDate = new Date(rawDate).toISOString().split('T')[0];
    if (startDate && transactionDate < startDate) return false;
    if (endDate && transactionDate > endDate) return false;
    return true;
};

const getStoreId = (transaction) => (
    transaction.store?.id || transaction.storeId || transaction.store?.storeId || null
);

const getStoreName = (transaction, stores, user) => {
    const storeId = getStoreId(transaction);
    const store = stores.find((item) => String(item.id) === String(storeId));
    return store?.name || transaction.store?.name || transaction.storeName || user?.storeName || `Filial #${storeId || '-'}`;
};

const getWorkerKey = (user) => {
    if (!user) return 'unknown';
    return user.id ? `user-${user.id}` : `name-${user.fullName || user.username || 'unknown'}`;
};

const getWorkerName = (user) => {
    if (!user) return 'Sistem';
    return user.fullName || user.username || 'İşçi';
};

const getSaleCost = (sale) => {
    if (!Array.isArray(sale.details)) return 0;

    return sale.details.reduce((sum, detail) => {
        const quantity = toNumber(detail.quantity);
        const buyPrice = toNumber(
            detail.originalBuyPrice ??
            detail.product?.purchasePrice ??
            detail.product?.lastBuyPrice
        );
        return sum + (quantity * buyPrice);
    }, 0);
};

const classifyIncome = (transaction) => {
    const type = transaction.type;
    const category = transaction.expenseCategory;
    const description = (transaction.description || '').toLowerCase();

    if (type === 'SALE_CASH' || type === 'SALE_CREDIT' || type === 'BEH_IN') return 'sales';
    if (
        type === 'DEBT_COLLECTION' ||
        category === 'CUSTOMER_PAYMENT' ||
        description.includes('müştəri ödənişi') ||
        description.includes('musteri odenisi')
    ) {
        return 'debt';
    }
    return null;
};

const classifyExpense = (transaction) => {
    const type = transaction.type;
    const category = transaction.expenseCategory;
    const description = (transaction.description || '').toLowerCase();

    if (category === 'COMPANY_PAYMENT' || type === 'SUPPLIER_PAYMENT') return 'companyPayment';
    if (category === 'VARIABLE') return 'variable';
    if (category === 'FIXED') return 'fixed';
    if (category === 'CREDIT') return 'credit';
    if (
        category === 'REFUND' ||
        type === 'REFUND_CASH' ||
        type === 'REFUND_CREDIT' ||
        description.includes('qaytarma') ||
        description.includes('vozvrat') ||
        description.includes('ləğv') ||
        description.includes('legv')
    ) {
        return 'refund';
    }
    if (category === 'MANAGER_SAFE_TRANSFER' || type === 'TRANSFER_OUT' || type === 'TRANSFER_IN') {
        return 'cashTransfer';
    }
    return 'other';
};

const getPercent = (value, total) => {
    if (!total) return 0;
    return Math.round((value / total) * 100);
};

const ReportsPage = () => {
    const user = useMemo(() => getCurrentUser(), []);
    const userRole = (user?.role || '').toUpperCase();
    const isSuperAdmin = userRole === 'ADMIN' || userRole === 'ROLE_ADMIN';
    const canViewReports = ['ADMIN', 'ROLE_ADMIN', 'MANAGER', 'ROLE_MANAGER', 'MUDUR', 'ROLE_MUDUR'].includes(userRole);
    const managedStoreIds = useMemo(() => user?.managedStoreIds || [], [user]);
    const canSelectStores = isSuperAdmin || managedStoreIds.length > 1;

    const defaultStore = canSelectStores ? 'all' : (user?.storeId || managedStoreIds[0] || 'all');

    const [stores, setStores] = useState([]);
    const [transactions, setTransactions] = useState([]);
    const [sales, setSales] = useState([]);
    const [selectedStore, setSelectedStore] = useState(defaultStore);
    const [startDate, setStartDate] = useState('');
    const [endDate, setEndDate] = useState('');
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    const loadData = useCallback(async () => {
        setLoading(true);
        setError('');

        try {
            const storesResponse = await getAllStores();
            const allStores = normalizeList(storesResponse);
            const allowedStores = isSuperAdmin
                ? allStores
                : allStores.filter((store) => managedStoreIds.map(String).includes(String(store.id)) || String(store.id) === String(user?.storeId));

            setStores(allowedStores);

            let loadedTransactions = [];
            let loadedSales = [];
            if (selectedStore === 'all') {
                if (isSuperAdmin) {
                    const [transactionsResponse, salesResponse] = await Promise.all([
                        getAllTransactions(null),
                        getAllSales(null)
                    ]);
                    loadedTransactions = normalizeList(transactionsResponse);
                    loadedSales = normalizeList(salesResponse);
                } else if (allowedStores.length > 0) {
                    const [transactionResponses, saleResponses] = await Promise.all([
                        Promise.all(allowedStores.map((store) => getAllTransactions(store.id).catch(() => []))),
                        Promise.all(allowedStores.map((store) => getAllSales(store.id).catch(() => [])))
                    ]);
                    loadedTransactions = transactionResponses.flatMap(normalizeList);
                    loadedSales = saleResponses.flatMap(normalizeList);
                } else {
                    const [transactionsResponse, salesResponse] = await Promise.all([
                        getAllTransactions(user?.storeId || null),
                        getAllSales(user?.storeId || null)
                    ]);
                    loadedTransactions = normalizeList(transactionsResponse);
                    loadedSales = normalizeList(salesResponse);
                }
            } else {
                const [transactionsResponse, salesResponse] = await Promise.all([
                    getAllTransactions(selectedStore),
                    getAllSales(selectedStore)
                ]);
                loadedTransactions = normalizeList(transactionsResponse);
                loadedSales = normalizeList(salesResponse);
            }

            const uniqueTransactions = Array.from(
                new Map(loadedTransactions.map((transaction, index) => [transaction.id || `tx-${index}`, transaction])).values()
            );
            const uniqueSales = Array.from(
                new Map(loadedSales.map((sale, index) => [sale.id || `sale-${index}`, sale])).values()
            );

            setTransactions(uniqueTransactions);
            setSales(uniqueSales);
        } catch (err) {
            console.error('Reports data error:', err);
            setError('Hesabat məlumatları yüklənərkən xəta baş verdi.');
        } finally {
            setLoading(false);
        }
    }, [isSuperAdmin, managedStoreIds, selectedStore, user]);

    useEffect(() => {
        if (canViewReports) {
            loadData();
        }
    }, [canViewReports, loadData]);

    const filteredTransactions = useMemo(() => {
        return transactions
            .filter((transaction) => {
                if (!isInDateRange(transaction, startDate, endDate)) return false;

                if (selectedStore !== 'all') {
                    return String(getStoreId(transaction)) === String(selectedStore);
                }
                return true;
            })
            .sort((a, b) => new Date(getTransactionDate(b) || 0) - new Date(getTransactionDate(a) || 0));
    }, [transactions, startDate, endDate, selectedStore]);

    const filteredSales = useMemo(() => {
        return sales.filter((sale) => {
            if (sale.status === 'RETURNED') return false;
            if (!isInDateRange(sale, startDate, endDate)) return false;

            if (selectedStore !== 'all') {
                return String(getStoreId(sale)) === String(selectedStore);
            }
            return true;
        });
    }, [sales, startDate, endDate, selectedStore]);

    const employeePerformance = useMemo(() => {
        const byEmployee = new Map();

        const ensureEmployee = (worker) => {
            const key = getWorkerKey(worker);
            if (!byEmployee.has(key)) {
                byEmployee.set(key, {
                    key,
                    name: getWorkerName(worker),
                    totalSales: 0,
                    totalExpenses: 0,
                    totalCost: 0,
                    grossProfit: 0,
                    refundProfit: 0,
                    netProfit: 0
                });
            }
            return byEmployee.get(key);
        };

        filteredSales.forEach((sale) => {
            const item = ensureEmployee(sale.user);
            const saleAmount = toNumber(sale.totalAmount);
            const cost = getSaleCost(sale);

            item.totalSales += saleAmount;
            item.totalCost += cost;
            item.grossProfit += saleAmount - cost;
        });

        sales.forEach((sale) => {
            if (sale.status !== 'RETURNED') return;
            if (!isInDateRange(sale, startDate, endDate)) return;
            if (selectedStore !== 'all' && String(getStoreId(sale)) !== String(selectedStore)) return;

            const item = ensureEmployee(sale.user);
            item.refundProfit += toNumber(sale.totalAmount) - getSaleCost(sale);
        });

        filteredTransactions.forEach((transaction) => {
            const amount = toNumber(transaction.amount);
            if (amount >= 0) return;

            const item = ensureEmployee(transaction.user);
            item.totalExpenses += Math.abs(amount);
        });

        return Array.from(byEmployee.values())
            .map((item) => ({
                ...item,
                netProfit: item.grossProfit - item.refundProfit - item.totalExpenses
            }))
            .filter((item) => (
                item.totalSales > 0 ||
                item.totalExpenses > 0 ||
                item.grossProfit !== 0 ||
                item.refundProfit !== 0 ||
                item.netProfit !== 0
            ))
            .sort((a, b) => b.totalSales - a.totalSales);
    }, [filteredSales, filteredTransactions, sales, startDate, endDate, selectedStore]);

    const report = useMemo(() => {
        const income = { sales: 0, debt: 0 };
        const expense = {
            companyPayment: 0,
            variable: 0,
            fixed: 0,
            credit: 0,
            refund: 0,
            cashTransfer: 0,
            other: 0
        };
        const byStore = new Map();

        filteredTransactions.forEach((transaction) => {
            const amount = toNumber(transaction.amount);
            const storeId = getStoreId(transaction) || 'unknown';
            const storeName = getStoreName(transaction, stores, user);

            if (amount > 0) {
                const key = classifyIncome(transaction);
                if (!key) return;
                if (!byStore.has(storeId)) {
                    byStore.set(storeId, {
                        id: storeId,
                        name: storeName,
                        income: 0,
                        expense: 0,
                        balance: 0,
                        count: 0,
                        grossProfit: 0
                    });
                }
                const storeSummary = byStore.get(storeId);
                storeSummary.count += 1;
                storeSummary.balance += amount;
                income[key] += amount;
                storeSummary.income += amount;
            } else if (amount < 0) {
                const key = classifyExpense(transaction);
                if (!byStore.has(storeId)) {
                    byStore.set(storeId, {
                        id: storeId,
                        name: storeName,
                        income: 0,
                        expense: 0,
                        balance: 0,
                        count: 0,
                        grossProfit: 0
                    });
                }
                const storeSummary = byStore.get(storeId);
                storeSummary.count += 1;
                storeSummary.balance += amount;
                expense[key] += Math.abs(amount);
                storeSummary.expense += Math.abs(amount);
            }
        });

        const totalIncome = Object.values(income).reduce((sum, value) => sum + value, 0);
        const totalExpense = Object.values(expense).reduce((sum, value) => sum + value, 0);

        filteredSales.forEach((sale) => {
            const storeId = getStoreId(sale) || 'unknown';
            const storeName = getStoreName(sale, stores, user);
            if (!byStore.has(storeId)) {
                byStore.set(storeId, {
                    id: storeId,
                    name: storeName,
                    income: 0,
                    expense: 0,
                    balance: 0,
                    count: 0,
                    grossProfit: 0
                });
            }
            const storeSummary = byStore.get(storeId);
            storeSummary.grossProfit = (storeSummary.grossProfit || 0) + toNumber(sale.totalAmount) - getSaleCost(sale);
        });

        return {
            income,
            expense,
            totalIncome,
            totalExpense,
            balance: totalIncome - totalExpense,
            byStore: Array.from(byStore.values()).sort((a, b) => b.balance - a.balance)
        };
    }, [filteredTransactions, filteredSales, stores, user]);

    if (!canViewReports) {
        return (
            <Container className="mt-5">
                <Alert variant="danger" className="text-center">
                    Bu səhifəyə giriş hüququnuz yoxdur.
                </Alert>
            </Container>
        );
    }

    return (
        <Container className="mt-4">
            <div className="d-flex justify-content-between align-items-center flex-wrap gap-3 mb-4">
                <div>
                    <h2 className="m-0 text-primary">
                        <FaChartPie className="me-2" />
                        Hesabatlar
                    </h2>
                    <div className="text-muted small mt-1">
                        Filiallar üzrə kassa mədaxil və məxaric analitikası
                    </div>
                </div>
                <Button variant="outline-primary" onClick={loadData} disabled={loading}>
                    <FaSyncAlt className="me-2" />
                    Yenilə
                </Button>
            </div>

            <div className="bg-light p-3 rounded mb-4 shadow-sm">
                <Row className="g-3 align-items-end">
                    {canSelectStores && (
                        <Col lg={4} md={6}>
                            <Form.Label className="fw-bold">Filial</Form.Label>
                            <InputGroup>
                                <InputGroup.Text>
                                    <FaStoreAlt />
                                </InputGroup.Text>
                                <Form.Select value={selectedStore} onChange={(event) => setSelectedStore(event.target.value)}>
                                    <option value="all">Bütün filiallar</option>
                                    {stores.map((store) => (
                                        <option key={store.id} value={store.id}>
                                            {store.name}
                                        </option>
                                    ))}
                                </Form.Select>
                            </InputGroup>
                        </Col>
                    )}
                    <Col lg={3} md={6}>
                        <Form.Label className="fw-bold">Başlanğıc tarix</Form.Label>
                        <InputGroup>
                            <InputGroup.Text>
                                <FaCalendarAlt />
                            </InputGroup.Text>
                            <Form.Control type="date" value={startDate} onChange={(event) => setStartDate(event.target.value)} />
                        </InputGroup>
                    </Col>
                    <Col lg={3} md={6}>
                        <Form.Label className="fw-bold">Son tarix</Form.Label>
                        <Form.Control type="date" value={endDate} onChange={(event) => setEndDate(event.target.value)} />
                    </Col>
                    <Col lg={2} md={6}>
                        <Button
                            variant="outline-secondary"
                            className="w-100"
                            onClick={() => {
                                setStartDate('');
                                setEndDate('');
                            }}
                        >
                            Sıfırla
                        </Button>
                    </Col>
                </Row>
            </div>

            {error && <Alert variant="danger">{error}</Alert>}

            {loading ? (
                <div className="text-center py-5">
                    <Spinner animation="border" variant="primary" />
                </div>
            ) : (
                <>
                    <Row className="g-3 mb-4">
                        <Col lg={4} md={6}>
                            <Card className="text-white bg-success h-100 shadow-sm">
                                <Card.Body>
                                    <div className="d-flex justify-content-between align-items-center">
                                        <div>
                                            <div className="small text-white-50">Ümumi mədaxil</div>
                                            <h3 className="mb-0">{formatCurrency(report.totalIncome)}</h3>
                                        </div>
                                        <FaArrowUp size={28} />
                                    </div>
                                </Card.Body>
                            </Card>
                        </Col>
                        <Col lg={4} md={6}>
                            <Card className="text-white bg-danger h-100 shadow-sm">
                                <Card.Body>
                                    <div className="d-flex justify-content-between align-items-center">
                                        <div>
                                            <div className="small text-white-50">Ümumi məxaric</div>
                                            <h3 className="mb-0">{formatCurrency(report.totalExpense)}</h3>
                                        </div>
                                        <FaArrowDown size={28} />
                                    </div>
                                </Card.Body>
                            </Card>
                        </Col>
                        <Col lg={4} md={12}>
                            <Card className="text-white bg-primary h-100 shadow-sm">
                                <Card.Body>
                                    <div className="d-flex justify-content-between align-items-center">
                                        <div>
                                            <div className="small text-white-50">Net kassa nəticəsi</div>
                                            <h3 className="mb-0">{formatCurrency(report.balance)}</h3>
                                        </div>
                                        <FaWallet size={28} />
                                    </div>
                                </Card.Body>
                            </Card>
                        </Col>
                    </Row>

                    <Row className="g-4 mb-4">
                        <Col lg={6}>
                            <Card className="shadow-sm h-100">
                                <Card.Header className="bg-white fw-bold">
                                    <FaMoneyBillWave className="me-2 text-success" />
                                    Mədaxil detalları
                                </Card.Header>
                                <Card.Body>
                                    {Object.entries(incomeLabels).map(([key, label]) => (
                                        <div key={key} className="mb-3">
                                            <div className="d-flex justify-content-between mb-1">
                                                <span>{label}</span>
                                                <strong>{formatCurrency(report.income[key])}</strong>
                                            </div>
                                            <ProgressBar
                                                variant={key === 'sales' ? 'success' : key === 'debt' ? 'primary' : 'secondary'}
                                                now={getPercent(report.income[key], report.totalIncome)}
                                                label={`${getPercent(report.income[key], report.totalIncome)}%`}
                                            />
                                        </div>
                                    ))}
                                </Card.Body>
                            </Card>
                        </Col>
                        <Col lg={6}>
                            <Card className="shadow-sm h-100">
                                <Card.Header className="bg-white fw-bold">
                                    <FaFileInvoiceDollar className="me-2 text-danger" />
                                    Məxaric detalları
                                </Card.Header>
                                <Card.Body>
                                    {Object.entries(expenseLabels).map(([key, label]) => (
                                        <div key={key} className="mb-3">
                                            <div className="d-flex justify-content-between mb-1">
                                                <span>{label}</span>
                                                <strong>{formatCurrency(report.expense[key])}</strong>
                                            </div>
                                            <ProgressBar
                                                variant={categoryBadgeMap[key] === 'light' ? 'secondary' : categoryBadgeMap[key]}
                                                now={getPercent(report.expense[key], report.totalExpense)}
                                                label={`${getPercent(report.expense[key], report.totalExpense)}%`}
                                            />
                                        </div>
                                    ))}
                                </Card.Body>
                            </Card>
                        </Col>
                    </Row>

                    <Card className="shadow-sm mb-4">
                        <Card.Header className="bg-white fw-bold">
                            <FaUsers className="me-2 text-primary" />
                            İşçilər üzrə performans
                        </Card.Header>
                        <Card.Body className="p-0">
                            <Table responsive hover className="m-0 align-middle">
                                <thead className="bg-light">
                                    <tr>
                                        <th className="px-3">İşçi</th>
                                        <th>Ümumi satış</th>
                                        <th>Ümumi xərc</th>
                                        <th>Maya dəyəri</th>
                                        <th>Vozvratın xeyri</th>
                                        <th>Ümumi xeyir</th>
                                        <th>Xalis xeyir</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    {employeePerformance.map((employee) => (
                                        <tr key={employee.key}>
                                            <td className="px-3 fw-bold">{employee.name}</td>
                                            <td className="text-success fw-bold">{formatCurrency(employee.totalSales)}</td>
                                            <td className="text-danger fw-bold">{formatCurrency(employee.totalExpenses)}</td>
                                            <td className="text-muted fw-bold">{formatCurrency(employee.totalCost)}</td>
                                            <td className={employee.refundProfit >= 0 ? 'text-warning fw-bold' : 'text-danger fw-bold'}>
                                                {formatCurrency(employee.refundProfit)}
                                            </td>
                                            <td className={employee.grossProfit >= 0 ? 'text-primary fw-bold' : 'text-danger fw-bold'}>
                                                {formatCurrency(employee.grossProfit)}
                                            </td>
                                            <td className={employee.netProfit >= 0 ? 'text-success fw-bold' : 'text-danger fw-bold'}>
                                                {formatCurrency(employee.netProfit)}
                                            </td>
                                        </tr>
                                    ))}
                                    {employeePerformance.length === 0 && (
                                        <tr>
                                            <td colSpan="7" className="text-center text-muted py-4">
                                                Seçilmiş filterlər üzrə işçi məlumatı yoxdur.
                                            </td>
                                        </tr>
                                    )}
                                </tbody>
                            </Table>
                        </Card.Body>
                    </Card>

                    <Card className="shadow-sm mb-4">
                        <Card.Header className="bg-white fw-bold">
                            <FaBuilding className="me-2 text-primary" />
                            Filiallar üzrə yekun
                        </Card.Header>
                        <Card.Body className="p-0">
                            <Table responsive hover className="m-0 align-middle">
                                <thead className="bg-light">
                                    <tr>
                                        <th className="px-3">Filial</th>
                                        <th>Mədaxil</th>
                                        <th>Məxaric</th>
                                        <th>Ümumi xeyir</th>
                                        <th>Net nəticə</th>
                                        <th>Əməliyyat sayı</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    {report.byStore.map((store) => (
                                        <tr key={store.id}>
                                            <td className="px-3 fw-bold">{store.name}</td>
                                            <td className="text-success fw-bold">{formatCurrency(store.income)}</td>
                                            <td className="text-danger fw-bold">{formatCurrency(store.expense)}</td>
                                            <td className={store.grossProfit >= 0 ? 'text-primary fw-bold' : 'text-danger fw-bold'}>
                                                {formatCurrency(store.grossProfit || 0)}
                                            </td>
                                            <td className={store.balance >= 0 ? 'text-primary fw-bold' : 'text-danger fw-bold'}>
                                                {formatCurrency(store.balance)}
                                            </td>
                                            <td>
                                                <Badge bg="light" text="dark" className="border">
                                                    {store.count}
                                                </Badge>
                                            </td>
                                        </tr>
                                    ))}
                                    {report.byStore.length === 0 && (
                                        <tr>
                                            <td colSpan="6" className="text-center text-muted py-4">
                                                Seçilmiş tarix aralığında məlumat yoxdur.
                                            </td>
                                        </tr>
                                    )}
                                </tbody>
                            </Table>
                        </Card.Body>
                    </Card>
                </>
            )}
        </Container>
    );
};

export default ReportsPage;
