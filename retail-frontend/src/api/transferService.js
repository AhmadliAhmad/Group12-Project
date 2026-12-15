import axios from './axiosConfig';

// 1. Yeni Transfer Göndər
export const createTransfer = async (transferData) => {
    // URL-dən '/api' silindi, çünki axiosConfig-də artıq var
    const response = await axios.post('/transfers/create', transferData);
    return response.data;
};

// 2. Gələn Transferləri Gətir
export const getIncomingTransfers = async () => {
    const response = await axios.get('/transfers/incoming');
    return response.data;
};

// 3. Transferi Qəbul Et
export const acceptTransfer = async (transferId) => {
    const response = await axios.post(`/transfers/accept/${transferId}`);
    return response.data;
};

// 4. Mağazalar arası Borc Ödənişi
export const payStoreDebt = async (toStoreId, amount) => {
    const response = await axios.post('/transfers/pay-debt', null, {
        params: {
            toStoreId: toStoreId,
            amount: amount
        }
    });
    return response.data;
};

export const getDebtToStore = async (storeId) => {
    const response = await axios.get(`/transfers/debt/${storeId}`);
    return response.data;
};