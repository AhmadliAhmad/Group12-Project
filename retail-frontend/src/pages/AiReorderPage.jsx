import React, { useEffect, useState } from 'react';
import { Container, Card, Table, Button, Form, Row, Col, Spinner, Badge, Alert } from 'react-bootstrap';
import { Link } from 'react-router-dom';
import { FaRobot, FaSyncAlt, FaShoppingCart, FaShieldAlt, FaClock, FaBoxOpen } from 'react-icons/fa';
import { getAllStores } from '../api/storeService';
import { getReorderSuggestions, getAiStatus } from '../api/aiService';
import { getCurrentUser } from '../api/authService';

const PRIORITY = {
    HIGH: { label: 'Yüksək', bg: 'danger' },
    MEDIUM: { label: 'Orta', bg: 'warning' },
    LOW: { label: 'Aşağı', bg: 'secondary' },
};

const FALLBACK_REASON = {
    AI_DISABLED: 'AI qoşulmayıb (API açarı yoxdur)',
    TIMEOUT: 'AI vaxtında cavab vermədi',
    API_ERROR: 'AI xidməti xəta qaytardı',
    REFUSAL: 'AI sorğunu rədd etdi',
    INVALID_OUTPUT: 'AI cavabı yoxlamadan keçmədi',
};

const AiReorderPage = () => {
    const user = getCurrentUser();
    const role = user?.role?.replace('ROLE_', '');
    const isAdmin = role === 'ADMIN';
    const canBuy = role === 'ADMIN' || role === 'MUDUR';

    const [stores, setStores] = useState([]);
    const [storeId, setStoreId] = useState(user?.storeId || '');
    const [aiEnabled, setAiEnabled] = useState(null);
    const [result, setResult] = useState(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    useEffect(() => {
        getAiStatus().then(s => setAiEnabled(s.aiEnabled)).catch(() => setAiEnabled(null));
        if (isAdmin) {
            getAllStores()
                .then(list => setStores(Array.isArray(list) ? list : (list.data || [])))
                .catch(() => setStores([]));
        }
    }, [isAdmin]);

    const loadSuggestions = async () => {
        setLoading(true);
        setError('');
        try {
            const data = await getReorderSuggestions(isAdmin ? storeId : null);
            setResult(data);
        } catch (e) {
            setResult(null);
            setError(e.response?.data?.message || 'Tövsiyə alınarkən xəta baş verdi.');
        } finally {
            setLoading(false);
        }
    };

    const isAi = result?.source === 'AI';

    return (
        <Container className="pb-5">
            <Card className="shadow-sm border-0 mb-4">
                <Card.Body>
                    <Row className="align-items-center g-3">
                        <Col md>
                            <h3 className="mb-1"><FaRobot className="me-2 text-primary" />AI Sifariş Tövsiyəsi</h3>
                            <div className="text-muted small">
                                AI filialın stokunu və son 7 / 30 günün satışlarını təhlil edir və hansı məhsuldan nə qədər
                                sifariş verməyi təklif edir. Hər cavab qaydalarla yoxlanılır; yoxlamadan keçməsə və ya AI cavab
                                verməsə, sistem qaydaya əsaslanan hesablamaya keçir.
                            </div>
                            {aiEnabled === false && (
                                <Badge bg="secondary" className="mt-2">AI qoşulmayıb: yalnız qaydaya əsaslanan tövsiyə</Badge>
                            )}
                        </Col>
                        {isAdmin && (
                            <Col md="auto">
                                <Form.Select value={storeId} onChange={e => { setStoreId(e.target.value); setResult(null); }}>
                                    {stores.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}
                                </Form.Select>
                            </Col>
                        )}
                        <Col md="auto">
                            <Button size="lg" onClick={loadSuggestions} disabled={loading}>
                                {loading
                                    ? <><Spinner size="sm" className="me-2" />AI təhlil edir...</>
                                    : <><FaSyncAlt className="me-2" />Tövsiyə al</>}
                            </Button>
                        </Col>
                    </Row>
                </Card.Body>
            </Card>

            {error && <Alert variant="danger">{error}</Alert>}

            {result && (
                <>
                    <Row className="g-3 mb-3">
                        <Col md={4}>
                            <Card className={`h-100 border-0 shadow-sm ${isAi ? 'bg-success-subtle' : 'bg-warning-subtle'}`}>
                                <Card.Body>
                                    <div className="small text-muted">Mənbə</div>
                                    <div className="fs-5 fw-bold">
                                        {isAi ? <><FaRobot className="me-2" />AI tövsiyəsi</> : <><FaShieldAlt className="me-2" />Qayda üzrə (ehtiyat)</>}
                                    </div>
                                    {!isAi && <div className="small">{FALLBACK_REASON[result.fallbackReason] || result.fallbackReason}</div>}
                                    {result.model && <div className="small text-muted">Model: {result.model}</div>}
                                </Card.Body>
                            </Card>
                        </Col>
                        <Col md={4}>
                            <Card className="h-100 border-0 shadow-sm">
                                <Card.Body>
                                    <div className="small text-muted"><FaClock className="me-1" />Cavab müddəti</div>
                                    <div className="fs-5 fw-bold">{(result.latencyMs / 1000).toFixed(1)} san</div>
                                    <div className="small text-muted">{result.storeName}</div>
                                </Card.Body>
                            </Card>
                        </Col>
                        <Col md={4}>
                            <Card className="h-100 border-0 shadow-sm">
                                <Card.Body>
                                    <div className="small text-muted"><FaBoxOpen className="me-1" />Yoxlanılan məhsul</div>
                                    <div className="fs-5 fw-bold">{result.productsChecked} məhsul, {result.items.length} sifariş</div>
                                    <div className="small text-muted">{new Date(result.generatedAt).toLocaleString('az-AZ')}</div>
                                </Card.Body>
                            </Card>
                        </Col>
                    </Row>

                    {result.checkErrors?.length > 0 && (
                        <Alert variant="warning">
                            <div className="fw-bold mb-1">AI-dan istifadə olunmadı. Səbəb:</div>
                            <ul className="mb-0 small">
                                {result.checkErrors.map((e, i) => <li key={i}>{e}</li>)}
                            </ul>
                        </Alert>
                    )}

                    <Card className="shadow-sm border-0">
                        <Card.Header className="bg-white d-flex justify-content-between align-items-center">
                            <span className="fw-bold">Sifariş siyahısı</span>
                            {canBuy && result.items.length > 0 && (
                                <Button as={Link} to="/purchase" variant="outline-primary" size="sm">
                                    <FaShoppingCart className="me-1" />Mal alışına keç
                                </Button>
                            )}
                        </Card.Header>
                        <Card.Body className="p-0">
                            {result.items.length === 0 ? (
                                <div className="text-center text-muted p-4">Hazırda sifariş verilməli məhsul yoxdur.</div>
                            ) : (
                                <Table hover responsive className="mb-0 align-middle">
                                    <thead className="table-light">
                                        <tr>
                                            <th>Məhsul</th>
                                            <th className="text-center">Satıla bilən</th>
                                            <th className="text-center">Minimum</th>
                                            <th className="text-center">Satış 7 / 30 gün</th>
                                            <th className="text-center">Sifariş</th>
                                            <th>Prioritet</th>
                                            <th>Səbəb</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {result.items.map(item => (
                                            <tr key={item.productId}>
                                                <td className="fw-semibold">{item.productName}</td>
                                                <td className="text-center">
                                                    {item.available}
                                                    {item.reserved > 0 && <div className="small text-muted">({item.stock} − {item.reserved} rezerv)</div>}
                                                </td>
                                                <td className="text-center">{item.minStock}</td>
                                                <td className="text-center">{item.sold7} / {item.sold30}</td>
                                                <td className="text-center fs-5 fw-bold text-primary">{item.quantity}</td>
                                                <td>
                                                    <Badge bg={PRIORITY[item.priority]?.bg || 'secondary'}>
                                                        {PRIORITY[item.priority]?.label || item.priority}
                                                    </Badge>
                                                </td>
                                                <td className="small">{item.reason}</td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </Table>
                            )}
                        </Card.Body>
                    </Card>
                </>
            )}
        </Container>
    );
};

export default AiReorderPage;
