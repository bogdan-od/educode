import apiClient from '@/axios.js'

const checkerService = {
    async getCheckers() {
        try {
            const response = await apiClient.get('/checker/my')
            return response.data || []
        } catch (error) {
            console.error('Error fetching checkers:', error)
            throw error
        }
    }
}

export default checkerService