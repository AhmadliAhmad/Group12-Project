import axios from './axiosConfig'; // Config faylından import edirik

const ENDPOINT = "/customers"; 

// Bütün müştəriləri gətir
export const getAllCustomers = async () => {
    const response = await axios.get(ENDPOINT);
    return response.data;
};

// Yeni müştəri yarat
export const createCustomer = async (customerData) => {
    const response = await axios.post(ENDPOINT, customerData);
    return response.data;
};

// Müştəri məlumatlarını yenilə
export const updateCustomer = async (id, customerData) => {
    const response = await axios.put(`${ENDPOINT}/${id}`, customerData);
    return response.data;
};

// Müştərini sil (Soft Delete)
export const deleteCustomer = async (id) => {
    const response = await axios.delete(`${ENDPOINT}/${id}`);
    return response.data;
};

// ID-yə görə tək müştərini gətir
export const getCustomerById = async (id) => {
    const response = await axios.get(`${ENDPOINT}/${id}`);
    return response.data;
};

// --- BORC ÖDƏNİŞİ ---
export const payCustomerDebt = async (id, amount) => {
    // Backend: POST /api/customers/{id}/pay?amount=...
    // Məbləği query parameter kimi göndəririk
    const response = await axios.post(`${ENDPOINT}/${id}/pay`, null, {
        params: { amount }
    });
    return response.data;
};

// ✅ YENİ ƏLAVƏ: Müştəri Tarixçəsini (Satış + Ödəniş) gətir
export const getCustomerHistory = async (id) => {
    const response = await axios.get(`${ENDPOINT}/${id}/history`);
    return response.data;
};