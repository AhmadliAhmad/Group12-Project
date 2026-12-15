import axios from './axiosConfig';

export const getReportData = async (startDate, endDate, storeId) => {
    // Backend: /api/reports?startDate=...&endDate=...&storeId=...
    const response = await axios.get('/reports', {
        params: { startDate, endDate, storeId }
    });
    return response.data;
};