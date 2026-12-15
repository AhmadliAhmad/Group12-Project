import axios from './axiosConfig';

// Backend endpointi (Controller-dəki @RequestMapping("/api/sales") ilə eyni olmalıdır)
const ENDPOINT = "/sales";

// 1. Bütün satışları gətir
export const getAllSales = async (storeId = null) => {
    const params = storeId ? { storeId } : {};
    const response = await axios.get(ENDPOINT, { params });
    return response.data;
};

// 2. Yeni satış yarat
export const createSale = async (saleData) => {
    const response = await axios.post(ENDPOINT, saleData);
    return response.data;
};

// 3. Satışı ləğv et (Stoka qaytar)
export const cancelSale = async (id) => {
    // Backend-də ləğv etmə endpointi necədirsə onu yazın. Məsələn: POST /sales/{id}/cancel
    const response = await axios.post(`${ENDPOINT}/${id}/cancel`);
    return response.data;
};

// 4. Rezervasiyanı (Beh) tamamla
export const completeReservation = async (data) => {
    // data = { saleId: 1, paymentType: 'CASH' }
    const response = await axios.post(`${ENDPOINT}/complete-reservation`, data);
    return response.data;
};

// 5. Barkod ilə satış tap (Əgər varsa)
export const getSaleByCode = async (code) => {
    const response = await axios.get(`${ENDPOINT}/code/${code}`);
    return response.data;
};

// 6. Qaytarma prosesi (Return)
export const processReturn = async (returnData) => {
    const response = await axios.post(`${ENDPOINT}/return`, returnData);
    return response.data;
};

// --- YENİ: BU FUNKSİYA ÇATIŞMIRDI ---
// 7. Satışı tamamilə sil (Bazadan) - Admin üçün
export const deleteSale = async (id) => {
    const response = await axios.delete(`${ENDPOINT}/${id}`);
    return response.data;
};
