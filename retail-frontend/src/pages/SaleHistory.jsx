import React, { useEffect, useState } from 'react';
import { Container, Table, Button, Badge, Modal, Form, Row, Col, InputGroup, Spinner } from 'react-bootstrap';
// ✅ YENİ: FaPrint əlavə edildi
import { FaHistory, FaEye, FaBan, FaCheckCircle, FaSearch, FaStoreAlt, FaCalendarAlt, FaStore, FaTrash, FaUser, FaStickyNote, FaPrint } from 'react-icons/fa';

// API Services
import { getAllSales, cancelSale, completeReservation, deleteSale } from '../api/saleService';
import { getAllStores } from '../api/storeService';
import { getCurrentUser } from '../api/authService';

// Utils
import { formatCurrency } from '../utils/currency';

const SaleHistory = () => {
    const user = getCurrentUser(); // { role: 'ADMIN', storeId: 1 ... }
    const isSuperAdmin = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN'); 
    const canManage = user && (user.role === 'ADMIN' || user.role === 'ROLE_ADMIN' || false);
    
    const hasMultipleStores = user?.managedStoreIds && user.managedStoreIds.length > 1;
    const showStoreDropdown = isSuperAdmin || hasMultipleStores;

    // --- DATA STATES ---
    const [sales, setSales] = useState([]);
    const [stores, setStores] = useState([]);
    const [loading, setLoading] = useState(true);

    // --- FILTER STATES ---
    const [searchTerm, setSearchTerm] = useState('');
    const defaultStore = isSuperAdmin ? 'all' : (hasMultipleStores ? String(user.managedStoreIds[0]) : String(user.storeId));
    const [selectedStore, setSelectedStore] = useState(defaultStore);
    const [startDate, setStartDate] = useState('');
    const [endDate, setEndDate] = useState('');

    // --- MODAL STATES ---
    const [selectedSale, setSelectedSale] = useState(null); // Detallar üçün
    const [showDetailModal, setShowDetailModal] = useState(false);
    
    const [saleToComplete, setSaleToComplete] = useState(null); // Beh tamamlamaq üçün
    const [completionType, setCompletionType] = useState("CASH"); // Ödəniş növü

    useEffect(() => {
        loadData();
    }, [selectedStore]);

    // --- MƏLUMAT YÜKLƏNMƏSİ ---
    const loadData = async () => {
        setLoading(true);
        try {
            const targetStoreId = selectedStore !== 'all' ? selectedStore : (isSuperAdmin ? null : user.storeId);
            const data = await getAllSales(targetStoreId);
            
            let dataArray = [];
            if (Array.isArray(data)) {
                dataArray = data;
            } else if (data && Array.isArray(data.data)) {
                dataArray = data.data;
            } else if (data && typeof data === 'object') {
                dataArray = [data]; 
            }

            const sortedData = dataArray.sort((a, b) => b.id - a.id);
            setSales(sortedData);

            if (showStoreDropdown) {
                const storesData = await getAllStores();
                let allStores = Array.isArray(storesData) ? storesData : (storesData?.data || []);
                if (!isSuperAdmin && hasMultipleStores) {
                    allStores = allStores.filter(s => user.managedStoreIds.includes(s.id));
                }
                setStores(allStores);
            }
        } catch (error) {
            console.error("Error loading sales:", error);
        } finally {
            setLoading(false);
        }
    };

    // ✅ YENİ: ÇAP ETMƏK FUNKSİYASI
    const handlePrint = (sale) => {
        const printWindow = window.open('', '', 'width=800,height=600');
        
        printWindow.document.write(`
            <html>
            <head>
                <title>Satış Çeki - ${sale.receiptCode || sale.id}</title>
                <style>
                    body { font-family: 'Courier New', monospace; padding: 20px; }
                    .header { text-align: center; margin-bottom: 20px; border-bottom: 2px dashed #000; padding-bottom: 10px; }
                    .details { margin-bottom: 15px; }
                    table { width: 100%; border-collapse: collapse; margin-top: 10px; }
                    th, td { border-bottom: 1px solid #ddd; padding: 8px; text-align: left; }
                    th { background-color: #f2f2f2; }
                    .totals { margin-top: 20px; text-align: right; font-size: 1.2em; font-weight: bold; }
                    .footer { text-align: center; margin-top: 30px; font-size: 0.8em; color: #555; }
                </style>
            </head>
            <body>
                <div class="header">
                    <h2>Sanitar Texnika POS</h2>
                    <p>Çek No: <strong>${sale.receiptCode || sale.id}</strong></p>
                    <p>Tarix: ${new Date(sale.date || sale.createdAt).toLocaleString('az-AZ')}</p>
                </div>
                
                <div class="details">
                    <p><strong>Müştəri:</strong> ${sale.customer ? sale.customer.fullName : "Adsız Müştəri"}</p>
                    <p><strong>Satıcı:</strong> ${sale.user ? sale.user.username : "-"}</p>
                    <p><strong>Ödəniş Növü:</strong> ${sale.paymentType === 'CASH' ? 'Nəğd' : 'Nisyə/Kredit'}</p>
                </div>

                <table>
                    <thead>
                        <tr>
                            <th>Məhsul</th>
                            <th>Say</th>
                            <th>Qiymət</th>
                            <th>Cəmi</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${sale.details ? sale.details.map(item => `
                            <tr>
                                <td>${item.product ? item.product.name : "Məhsul"}</td>
                                <td>${item.quantity}</td>
                                <td>${formatCurrency(item.sellPrice)}</td>
                                <td>${formatCurrency(item.quantity * item.sellPrice)}</td>
                            </tr>
                        `).join('') : ''}
                    </tbody>
                </table>

                <div class="totals">
                    <p>Yekun Məbləğ: ${formatCurrency(sale.totalAmount)}</p>
                    <p>Ödənilən: ${formatCurrency(sale.paidAmount)}</p>
                    ${(sale.totalAmount - sale.paidAmount) > 0 ? 
                        `<p style="color:red;">Qalıq Borc: ${formatCurrency(sale.totalAmount - sale.paidAmount)}</p>` : ''
                    }
                </div>

                <div class="footer">
                    <p>Bizi seçdiyiniz üçün təşəkkür edirik!</p>
                </div>
            </body>
            </html>
        `);
        
        printWindow.document.close();
        printWindow.print();
    };

    // --- FİLTER MƏNTİQİ ---
    const filteredSales = sales.filter(sale => {
        // 2. AXTARIŞ (Müştəri adı, Çek Kodu/ID, və ya Qaimə Kodu)
        const searchLower = searchTerm.toLowerCase();
        const customerName = sale.customerName || (sale.customer ? sale.customer.fullName : "") || "";
        const receiptCode = sale.receiptCode || String(sale.id);
        const invoiceCode = sale.invoiceCode || "";
        
        const searchMatch = 
            customerName.toLowerCase().includes(searchLower) || 
            receiptCode.toLowerCase().includes(searchLower) ||
            invoiceCode.toLowerCase().includes(searchLower);

        // 3. TARİX FİLTERİ
        let dateMatch = true;
        if (startDate || endDate) {
            const rawDate = sale.date || sale.createdAt;
            if (rawDate) {
                const saleDate = new Date(rawDate).toISOString().split('T')[0];
                if (startDate && saleDate < startDate) dateMatch = false;
                if (endDate && saleDate > endDate) dateMatch = false;
            }
        }

        return searchMatch && dateMatch;
    });

    // --- ACTIONS ---
    
    // YALNIZ ADMIN
    const handleCancel = async (id) => {
        if (window.confirm("Bu satışı ləğv etmək istədiyinizə əminsiniz? Məhsullar stoka qayıdacaq.")) {
            try {
                await cancelSale(id);
                alert("Satış ləğv edildi və mallar qaytarıldı! ↩️");
                loadData();
            } catch (error) {
                alert("Ləğv etmək mümkün olmadı.");
            }
        }
    };

    // YALNIZ ADMIN
    const handleDelete = async (id) => {
        if (window.confirm("DİQQƏT: Bu satışı bazadan tamamilə silmək istəyirsiniz?")) {
            try {
                await deleteSale(id);
                loadData();
            } catch (error) {
                alert("Silmək mümkün olmadı.");
            }
        }
    }

    const handleComplete = async () => {
        if (!saleToComplete) return;
        try {
            await completeReservation({
                saleId: saleToComplete.id,
                paymentType: completionType
            });
            alert("Ödəniş tamamlandı! Satış bağlandı. ✅");
            setSaleToComplete(null);
            loadData();
        } catch (error) {
            alert("Xəta baş verdi.");
        }
    };

    const showDetails = (sale) => {
        setSelectedSale(sale);
        setShowDetailModal(true);
    };

    return (
        <Container className="mt-4">
            {/* BAŞLIQ */}
            <div className="d-flex justify-content-between align-items-center mb-4">
                <h2 className="text-primary m-0"><FaHistory className="me-2"/> Satış Tarixçəsi</h2>
                <Badge bg="secondary" className="fs-6">Cəmi: {filteredSales.length} satış</Badge>
            </div>

            {/* --- FİLTER PANELİ --- */}
            <div className="bg-light p-3 rounded mb-4 shadow-sm">
                <Row className="g-3 align-items-center">
                    
                    {/* 1. AXTARIŞ */}
                    <Col md={3}>
                        <InputGroup>
                            <InputGroup.Text className="bg-white border-end-0"><FaSearch className="text-muted"/></InputGroup.Text>
                            <Form.Control
                                placeholder="Müştəri, Çek Kodu, Qaimə Kodu..."
                                value={searchTerm}
                                onChange={(e) => setSearchTerm(e.target.value)}
                                className="border-start-0 ps-0"
                            />
                        </InputGroup>
                    </Col>

                    {/* 2. MAĞAZA SEÇİMİ (YALNIZ ADMIN) */}
                    {showStoreDropdown && (
                        <Col md={3}>
                            <InputGroup>
                                <InputGroup.Text className="bg-white border-end-0 text-primary"><FaStoreAlt/></InputGroup.Text>
                                <Form.Select 
                                    value={selectedStore}
                                    onChange={(e) => setSelectedStore(e.target.value)}
                                    className="border-start-0 ps-2 fw-bold text-primary"
                                    style={{ cursor: 'pointer' }}
                                >
                                    {isSuperAdmin && <option value="all">Bütün Filiallar (Hamısı)</option>}
                                    {stores.map(store => (
                                        <option key={store.id} value={store.id}>{store.name}</option>
                                    ))}
                                </Form.Select>
                            </InputGroup>
                        </Col>
                    )}

                    {/* 3. TARİX ARALIĞI */}
                    <Col md={showStoreDropdown ? 6 : 9}>
                        <div className="d-flex gap-2">
                            <InputGroup>
                                <InputGroup.Text className="bg-white"><FaCalendarAlt className="text-muted"/></InputGroup.Text>
                                <Form.Control 
                                    type="date" 
                                    value={startDate} 
                                    onChange={(e) => setStartDate(e.target.value)} 
                                    title="Başlanğıc Tarix"
                                />
                            </InputGroup>
                            <span className="align-self-center">-</span>
                            <InputGroup>
                                <Form.Control 
                                    type="date" 
                                    value={endDate} 
                                    onChange={(e) => setEndDate(e.target.value)} 
                                    title="Bitmə Tarixi"
                                />
                            </InputGroup>
                            
                            {(startDate || endDate) && (
                                <Button variant="outline-secondary" onClick={() => { setStartDate(''); setEndDate(''); }}>
                                    Sıfırla
                                </Button>
                            )}
                        </div>
                    </Col>
                </Row>
            </div>

            {/* --- CƏDVƏL --- */}
            {loading ? (
                <div className="text-center py-5">
                    <Spinner animation="border" variant="primary" />
                    <p className="mt-2 text-muted">Yüklənir...</p>
                </div>
            ) : (
                <Table striped bordered hover responsive className="shadow-sm align-middle bg-white">
                    <thead className="bg-light">
                        <tr>
                            <th>#</th>
                            <th>Qaimə Kodu</th>
                            <th>Tarix</th>
                            <th>Müştəri</th>
                            <th>İcraçı</th>

                            {showStoreDropdown && <th>Filial</th>}
                            
                            <th>Qeyd</th>

                            <th>Məbləğ</th>
                            <th>Ödənilən</th>
                            <th>Qalıq</th>
                            <th>Status</th>
                            <th className="text-center">Əməliyyatlar</th>
                        </tr>
                    </thead>
                    <tbody>
                        {filteredSales.length > 0 ? (
                            filteredSales.map((sale) => (
                                <tr key={sale.id}>
                                    <td>{sale.receiptCode || sale.id}</td>
                                    <td><Badge bg="secondary">{sale.invoiceCode || "-"}</Badge></td>
                                    
                                    <td>
                                        {new Date(sale.date || sale.createdAt).toLocaleDateString('az-AZ')}
                                        <br/>
                                        <small className="text-muted">
                                            {new Date(sale.date || sale.createdAt).toLocaleTimeString('az-AZ', {hour: '2-digit', minute:'2-digit'})}
                                        </small>
                                    </td>
                                    
                                    <td className="fw-bold">{sale.customer ? sale.customer.fullName : "Adsız"}</td>
                                    
                                    <td className="text-muted small">
                                        <FaUser className="me-1 text-secondary"/>
                                        {sale.user ? sale.user.username : "Naməlum"}
                                    </td>

                                    {/* Mağaza adı */}
                                    {showStoreDropdown && (
                                        <td className="text-muted small">
                                            <Badge bg="light" text="dark" className="border">
                                                <FaStore className="me-1"/>
                                                {sale.store?.name || 'Məlum deyil'}
                                            </Badge>
                                        </td>
                                    )}

                                    {/* Qeyd (Description) */}
                                    <td style={{maxWidth: '150px'}} title={sale.description}>
                                        {sale.description ? (
                                            <span className="text-dark small d-inline-block text-truncate w-100">
                                                {sale.description}
                                            </span>
                                        ) : (
                                            <span className="text-muted small">-</span>
                                        )}
                                    </td>

                                    <td>{formatCurrency(sale.totalAmount)}</td>
                                    <td className="text-info">{formatCurrency(sale.paidAmount)}</td>
                                    
                                    <td className="text-danger fw-bold">
                                        {sale.status === 'RESERVED' 
                                            ? formatCurrency(sale.totalAmount - sale.paidAmount) 
                                            : '-'}
                                    </td>

                                    <td>
                                        {sale.status === 'COMPLETED' && <Badge bg="success">TAMAMLANIB</Badge>}
                                        {sale.status === 'RESERVED' && <Badge bg="warning" text="dark">BEH (REZERV)</Badge>}
                                        {sale.status === 'RETURNED' && <Badge bg="danger">QAYTARILIB</Badge>}
                                    </td>
                                    
                                    <td className="text-center">
                                        <div className="d-flex justify-content-center gap-1">
                                            
                                            {/* BAXIŞ - HAMI GÖRÜR */}
                                            <Button variant="info" size="sm" className="text-white" onClick={() => showDetails(sale)} title="Baxış">
                                                <FaEye />
                                            </Button>

                                            {/* ✅ YENİ: PRINT DÜYMƏSİ */}
                                            <Button variant="secondary" size="sm" onClick={() => handlePrint(sale)} title="Çap et">
                                                <FaPrint />
                                            </Button>

                                            {/* BEH TAMAMLAMAQ - HAMI GÖRÜR */}
                                            {sale.status === 'RESERVED' && (
                                                <Button variant="success" size="sm" onClick={() => setSaleToComplete(sale)} title="Borcu Bağla">
                                                    <FaCheckCircle />
                                                </Button>
                                            )}

                                            {/* 🔥 LƏĞV ETMƏK - YALNIZ ADMIN 🔥 */}
                                            {canManage && sale.status !== 'RETURNED' && (
                                                <Button variant="danger" size="sm" onClick={() => handleCancel(sale.id)} title="Ləğv et">
                                                    <FaBan />
                                                </Button>
                                            )}

                                            {/* 🔥 BAZADAN SİLMƏK - YALNIZ ADMIN 🔥 */}
                                            {canManage && sale.status === 'RETURNED' && (
                                                <Button variant="outline-danger" size="sm" onClick={() => handleDelete(sale.id)} title="Bazadan Sil">
                                                    <FaTrash />
                                                </Button>
                                            )}
                                        </div>
                                    </td>
                                </tr>
                            ))
                        ) : (
                            <tr><td colSpan={showStoreDropdown ? 11 : 10} className="text-center py-4">Heç bir satış tapılmadı.</td></tr>
                        )}
                    </tbody>
                </Table>
            )}

            {/* --- MODAL: DETALLAR --- */}
            <Modal show={showDetailModal} onHide={() => setShowDetailModal(false)} size="lg" centered>
                <Modal.Header closeButton><Modal.Title>Satış Detalları (#{selectedSale?.receiptCode || selectedSale?.id})</Modal.Title></Modal.Header>
                <Modal.Body>
                    {selectedSale && (
                        <>
                            {selectedSale.description && (
                                <div className="alert alert-secondary mb-3 d-flex align-items-start">
                                    <FaStickyNote className="mt-1 me-2 text-secondary"/>
                                    <div>
                                        <strong>Qeyd:</strong> {selectedSale.description}
                                    </div>
                                </div>
                            )}

                            <Table size="sm" striped bordered hover>
                                <thead className="bg-light">
                                    <tr>
                                        <th>Malın Adı</th>
                                        <th>Say</th>
                                        <th>Qiymət</th>
                                        <th>Cəm</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    {selectedSale.details && selectedSale.details.map((d, i) => (
                                        <tr key={i}>
                                            <td>
                                                {d.product ? d.product.name : <span className="text-danger">Məhsul silinib</span>}
                                            </td>
                                            <td>{d.quantity}</td>
                                            <td>{formatCurrency(d.sellPrice)}</td>
                                            <td className="fw-bold">{formatCurrency((d.sellPrice || 0) * d.quantity)}</td>
                                        </tr>
                                    ))}
                                </tbody>
                            </Table>
                        </>
                    )}
                </Modal.Body>
                <Modal.Footer>
                    {/* Modaldan da Çap düyməsi əlavə edə bilərik */}
                    <Button variant="secondary" onClick={() => handlePrint(selectedSale)}>
                        <FaPrint className="me-1"/> Çap et
                    </Button>
                    <Button variant="outline-secondary" onClick={() => setShowDetailModal(false)}>Bağla</Button>
                </Modal.Footer>
            </Modal>

            {/* --- MODAL: BORCU BAĞLA (BEH) --- */}
            <Modal show={!!saleToComplete} onHide={() => setSaleToComplete(null)} centered>
                <Modal.Header closeButton><Modal.Title>Ödənişi Tamamla</Modal.Title></Modal.Header>
                <Modal.Body>
                    {saleToComplete && (
                        <div>
                            <h4 className="text-center text-primary mb-3">
                                Qalıq Borc: {formatCurrency(saleToComplete.totalAmount - saleToComplete.paidAmount)}
                            </h4>
                            <p className="text-center text-muted">Müştəri bu məbləği necə ödəyir?</p>
                            <div className="d-flex gap-3 justify-content-center mt-4">
                                <Button 
                                    size="lg"
                                    variant={completionType === 'CASH' ? 'success' : 'outline-secondary'}
                                    onClick={() => setCompletionType('CASH')}
                                >
                                    💵 Nağd
                                </Button>
                                <Button 
                                    size="lg"
                                    variant={completionType === 'CREDIT' ? 'warning' : 'outline-secondary'}
                                    onClick={() => setCompletionType('CREDIT')}
                                >
                                    📒 Nisyə
                                </Button>
                            </div>
                        </div>
                    )}
                </Modal.Body>
                <Modal.Footer>
                    <Button variant="secondary" onClick={() => setSaleToComplete(null)}>Bağla</Button>
                    <Button variant="primary" onClick={handleComplete}>Ödənişi Təsdiqlə</Button>
                </Modal.Footer>
            </Modal>
        </Container>
    );
};

export default SaleHistory;
