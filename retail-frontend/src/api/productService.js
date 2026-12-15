import axios from './axiosConfig';

const API_URL = "/products";

// 1. Məhsulları Gətir (Filter ilə)
export const getAllProducts = async (storeId = null) => {
    const params = storeId ? { storeId } : {};
    const response = await axios.get(API_URL, { params });
    return response.data;
};

// 2. Yeni Məhsul Yarat
export const createProduct = async (productData) => {
    const response = await axios.post(API_URL, productData);
    return response.data;
};

// ✅ 3. YENİ: Məhsulu Yenilə (Edit - Ad, Barkod, Maya dəyəri və s.)
export const updateProduct = async (id, productData) => {
    // Backend: PUT /api/products/{id}
    const response = await axios.put(`${API_URL}/${id}`, productData);
    return response.data;
};

// 4. Stoku Yenilə (Sadəcə say dəyişimi üçün - Məs: Satış/Alış zamanı)
export const updateStock = async (id, change) => {
    const response = await axios.put(`${API_URL}/${id}/stock`, null, {
        params: { change }
    });
    return response.data;
};

// 5. Məhsulu Sil
export const deleteProduct = async (id) => {
    await axios.delete(`${API_URL}/${id}`);
};

// 6. Məhsul Tarixçəsi
export const getProductHistory = async (id) => {
    // Backend: GET /api/products/{id}/history
    const response = await axios.get(`${API_URL}/${id}/history`);
    return response.data;
};