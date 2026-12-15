import React from 'react';
import { Table, Button, Badge } from 'react-bootstrap';
import { FaEdit, FaTrash } from 'react-icons/fa';
import { formatCurrency } from '../utils/currency'; // Yazdığımız köməkçi funksiya

/**
 * Məhsul Cədvəli Komponenti
 * Props:
 * - products: Göstəriləcək məhsul siyahısı (Array)
 * - onDelete: Silmə düyməsi basılanda işləyəcək funksiya
 */
const ProductTable = ({ products, onDelete }) => {
    return (
        <Table striped bordered hover responsive>
            <thead className="bg-dark text-white">
                <tr>
                    <th>#</th>
                    <th>Məhsul Adı</th>
                    <th>Barkod</th>
                    <th>Stok Vəziyyəti</th>
                    <th>Satış Qiyməti</th>
                    <th>Əməliyyatlar</th>
                </tr>
            </thead>
            <tbody>
                {products.map((product, index) => (
                    <tr key={product.id}>
                        <td>{index + 1}</td>
                        <td>{product.name}</td>
                        <td>{product.barcode}</td>
                        <td>
                            {/* Stok 5-dən azdırsa qırmızı rəngdə xəbərdarlıq edir */}
                            <Badge bg={product.stockQuantity < 5 ? 'danger' : 'success'}>
                                {product.stockQuantity} ədəd
                            </Badge>
                        </td>
                        {/* Qiyməti formatlayırıq */}
                        <td>{formatCurrency(product.sellPrice)}</td>
                        <td>
                            <Button variant="outline-warning" size="sm" className="me-2">
                                <FaEdit />
                            </Button>
                            {/* Silmə funksiyasını çağırırıq */}
                            <Button 
                                variant="outline-danger" 
                                size="sm"
                                onClick={() => onDelete(product.id)}
                            >
                                <FaTrash />
                            </Button>
                        </td>
                    </tr>
                ))}
            </tbody>
        </Table>
    );
};

export default ProductTable;