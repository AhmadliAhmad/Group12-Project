import React, { useState } from 'react';
import { Container, Row, Col, Card, Form, Button, Table, InputGroup, Spinner, Badge } from 'react-bootstrap';
import { FaSearch, FaArrowRight, FaTrash, FaUndo, FaMoneyBillWave, FaCreditCard, FaExclamationTriangle } from 'react-icons/fa';
import { getSaleByCode, processReturn } from '../api/saleService';
import { formatCurrency } from '../utils/currency';

const ReturnPage = () => {
    // --- STATE-lər ---
    const [searchCode, setSearchCode] = useState("");
    const [originalSale, setOriginalSale] = useState(null); // Tapılan köhnə çek
    
    const [returnCart, setReturnCart] = useState([]); // Qaytarılacaq mallar siyahısı
    const [refundType, setRefundType] = useState("CASH"); // Pulu necə qaytarırıq?
    
    // Yüklənmə statusları
    const [loadingSearch, setLoadingSearch] = useState(false);
    const [submitting, setSubmitting] = useState(false);

    // 1. ÇEKİ AXTAR (Ağıllı Axtarış)
    const handleSearch = async (e) => {
        e.preventDefault();
        if (!searchCode.trim()) return;

        setLoadingSearch(true);
        setOriginalSale(null); // Köhnə nəticəni təmizlə
        setReturnCart([]);     // Səbəti təmizlə

        try {
            // Backend artıq "S-" prefiksini və boşluqları özü həll edir
            const data = await getSaleByCode(searchCode.trim());
            
            setOriginalSale(data);
            
            // Pulu həmişə Nağd (CASH) qaytarırıq, Nisyədən Sil ləğv edildi
            setRefundType("CASH"); 

        } catch (error) {
            console.error("Axtarış xətası:", error);
            alert("Çek tapılmadı! Kodu düzgün yoxlayın (Məs: S-12345).");
        } finally {
            setLoadingSearch(false);
        }
    };

    // 2. MALI QAYTARMA SƏBƏTİNƏ AT
    const addToReturnCart = (detail) => {
        // Artıq səbətdə varmı?
        const exists = returnCart.find(item => item.productId === detail.product.id);
        if (exists) return; 

        // Səbətə əlavə et (Defolt olaraq 1 ədəd)
        const itemToReturn = {
            productId: detail.product.id,
            productName: detail.product.name,
            originalPrice: detail.sellPrice, // Satıldığı qiymət
            maxQuantity: detail.quantity,    // Maksimum neçə dənə qaytara bilər?
            returnQuantity: 1
        };
        setReturnCart([...returnCart, itemToReturn]);
    };

    // ✅ YENİ: SAYI DƏYİŞDİR (Maksimum limiti yoxlayır)
    const updateReturnQuantity = (id, value, maxQuantity) => {
        // 1. Əgər boşdursa, silirik ki, istifadəçi rahat yaza bilsin
        if (value === "") {
            setReturnCart(returnCart.map(item => 
                item.productId === id ? { ...item, returnQuantity: "" } : item
            ));
            return;
        }

        const qty = parseInt(value, 10);

        // 2. Əgər rəqəm deyilsə və ya 0-dan kiçikdirsə, heç nə etmə
        if (isNaN(qty) || qty < 0) return;

        // 3. ƏSAS ŞƏRT: Əgər yazılan say Maksimumdan çoxdursa, DƏYİŞDİRMƏ (Olduğu kimi qalsın)
        if (qty > maxQuantity) {
            // İstəyə bağlı alert verə bilərsiniz
            return; 
        }

        // 4. Hər şey qaydasındadırsa, state-i yenilə
        setReturnCart(returnCart.map(item => 
            item.productId === id ? { ...item, returnQuantity: qty } : item
        ));
    };

    // 4. SƏBƏTDƏN SİL
    const removeFromCart = (id) => {
        setReturnCart(returnCart.filter(item => item.productId !== id));
    };

    // CƏMİ HESABLA
    const calculateTotalRefund = () => {
        return returnCart.reduce((acc, item) => {
            const qty = parseInt(item.returnQuantity) || 0;
            return acc + (item.originalPrice * qty);
        }, 0);
    };

    // 5. TƏSDİQLƏ (BACKEND-Ə GÖNDƏR)
    const handleSubmit = async () => {
        if (returnCart.length === 0) {
            alert("Qaytarılacaq məhsul seçilməyib!");
            return;
        }
        if (!window.confirm("Qaytarma əməliyyatını təsdiqləyirsiniz?")) return;

        setSubmitting(true);
        
        const requestData = {
            originalReceiptCode: originalSale.receiptCode,
            paymentType: refundType,
            items: returnCart.map(item => ({
                productId: item.productId,
                quantity: parseInt(item.returnQuantity) || 0,
                price: item.originalPrice
            }))
        };

        try {
            await processReturn(requestData);
            alert("Mal uğurla geri qaytarıldı! ✅");
            
            // Ekranı təmizlə
            setOriginalSale(null);
            setReturnCart([]);
            setSearchCode("");
        } catch (error) {
            console.error(error);
            alert("Xəta baş verdi! " + (error.response?.data?.message || ""));
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <Container fluid className="mt-4">
            <h3 className="mb-4 text-danger"><FaUndo className="me-2"/> Mal Qaytarma (Refund)</h3>

            {/* AXTARIŞ PANELI */}
            <Card className="mb-4 shadow-sm">
                <Card.Body>
                    <Form onSubmit={handleSearch}>
                        <InputGroup>
                            <InputGroup.Text><FaSearch /></InputGroup.Text>
                            <Form.Control 
                                placeholder="Çek Kodunu daxil edin (Məs: 8492 və ya S-8492)" 
                                value={searchCode}
                                onChange={(e) => setSearchCode(e.target.value)}
                                autoFocus
                            />
                            <Button variant="primary" type="submit" disabled={loadingSearch || !searchCode}>
                                {loadingSearch ? <Spinner animation="border" size="sm"/> : "Axtar"}
                            </Button>
                        </InputGroup>
                    </Form>
                </Card.Body>
            </Card>

            {originalSale && (
                <Row>
                    {/* --- SOL TƏRƏF: KÖHNƏ ÇEK --- */}
                    <Col md={6}>
                        <Card className="shadow-sm border-primary h-100">
                            <Card.Header className="bg-primary text-white d-flex justify-content-between align-items-center">
                                <strong>Orijinal Çek: {originalSale.receiptCode}</strong>
                                <span>{new Date(originalSale.date || originalSale.createdAt).toLocaleDateString()}</span>
                            </Card.Header>
                            <Card.Body>
                                <div className="mb-3 d-flex justify-content-between">
                                    <span><strong>Müştəri:</strong> {originalSale.customer ? originalSale.customer.fullName : "Ümumi"}</span>
                                    <span>
                                        Status: 
                                        {originalSale.status === 'RETURNED' 
                                            ? <Badge bg="danger" className="ms-2">ARTIQ QAYTARILIB!</Badge> 
                                            : <Badge bg="success" className="ms-2">{originalSale.status}</Badge>
                                        }
                                    </span>
                                </div>

                                {/* XƏBƏRDARLIQ: Əgər artıq qaytarılıbsa */}
                                {originalSale.status === 'RETURNED' && (
                                    <div className="alert alert-warning">
                                        <FaExclamationTriangle className="me-2"/> 
                                        Diqqət: Bu çek üzrə artıq qaytarma əməliyyatı icra olunub.
                                    </div>
                                )}

                                <Table striped hover size="sm">
                                    <thead>
                                        <tr>
                                            <th>Mal</th>
                                            <th>Say</th>
                                            <th>Qiymət</th>
                                            <th>Seç</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {originalSale.details.map((detail, idx) => (
                                            <tr key={idx}>
                                                <td>{detail.product ? detail.product.name : <span className="text-danger">Silinib</span>}</td>
                                                <td>{detail.quantity}</td>
                                                <td>{formatCurrency(detail.sellPrice)}</td>
                                                <td>
                                                    <Button 
                                                        variant="outline-primary" size="sm" 
                                                        onClick={() => addToReturnCart(detail)}
                                                        disabled={
                                                            returnCart.some(i => i.productId === detail.product?.id) || 
                                                            originalSale.status === 'RETURNED' ||
                                                            !detail.product // Məhsul silinibsa
                                                        }
                                                    >
                                                        <FaArrowRight />
                                                    </Button>
                                                </td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </Table>
                            </Card.Body>
                        </Card>
                    </Col>

                    {/* --- SAĞ TƏRƏF: QAYTARMA SƏBƏTİ --- */}
                    <Col md={6}>
                        <Card className="shadow-sm border-danger h-100">
                            <Card.Header className="bg-danger text-white d-flex justify-content-between">
                                <span>Qaytarılacaq Mallar</span>
                                <strong>Cəm: {formatCurrency(calculateTotalRefund())}</strong>
                            </Card.Header>
                            <Card.Body className="d-flex flex-column">
                                <Table bordered>
                                    <thead>
                                        <tr>
                                            <th>Mal</th>
                                            <th width="100">Qaytarılan Say</th>
                                            <th>Məbləğ</th>
                                            <th></th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {returnCart.map(item => (
                                            <tr key={item.productId}>
                                                <td>{item.productName}</td>
                                                <td>
                                                    {/* ✅ YENİ: Sadə input (Scroll yoxdur, Maks limiti var) */}
                                                    <Form.Control 
                                                        type="text" 
                                                        inputMode="numeric"
                                                        size="sm"
                                                        className="text-center fw-bold"
                                                        value={item.returnQuantity}
                                                        onChange={(e) => updateReturnQuantity(item.productId, e.target.value, item.maxQuantity)}
                                                        maxLength={String(item.maxQuantity).length} // Maks rəqəm uzunluğu
                                                    />
                                                    <Form.Text className="text-muted small">
                                                        Maks: {item.maxQuantity}
                                                    </Form.Text>
                                                </td>
                                                <td>{formatCurrency((parseInt(item.returnQuantity) || 0) * item.originalPrice)}</td>
                                                <td>
                                                    <Button variant="danger" size="sm" onClick={() => removeFromCart(item.productId)}>
                                                        <FaTrash />
                                                    </Button>
                                                </td>
                                            </tr>
                                        ))}
                                        {returnCart.length === 0 && (
                                            <tr><td colSpan="4" className="text-center text-muted">Soldan məhsul seçin...</td></tr>
                                        )}
                                    </tbody>
                                </Table>
                                
                                <div className="mt-auto pt-3 border-top">
                                    <div className="d-flex align-items-center mb-3 text-success fw-bold">
                                        <FaMoneyBillWave className="me-2"/> Qaytarılacaq məbləğ Nağd (Kassadan) çıxılacaq.
                                    </div>
                                    <Button 
                                        variant="danger" size="lg" className="w-100" 
                                        onClick={handleSubmit} 
                                        disabled={returnCart.length === 0 || submitting}
                                    >
                                        {submitting ? <Spinner animation="border" size="sm"/> : "QAYTARMANI TƏSDİQLƏ"}
                                    </Button>
                                </div>
                            </Card.Body>
                        </Card>
                    </Col>
                </Row>
            )}
        </Container>
    );
};

export default ReturnPage;