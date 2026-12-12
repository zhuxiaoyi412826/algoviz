import request from './request'

export const learningApi = {
  // 学习计划
  paths: (params?: any) => request.get('/admin/learning/paths', { params }),
  pathProblems: (id: number) => request.get(`/admin/learning/paths/${id}/problems`),
  createPath: (data: any) => request.post('/admin/learning/paths', data),
  updatePath: (id: number, data: any) => request.put(`/admin/learning/paths/${id}`, data),
  savePathProblems: (id: number, problems: any[]) =>
    request.put(`/admin/learning/paths/${id}/problems`, { problems }),
  deletePath: (id: number) => request.delete(`/admin/learning/paths/${id}`),

  // 专栏课程
  courses: (params?: any) => request.get('/admin/learning/courses', { params }),
  createCourse: (data: any) => request.post('/admin/learning/courses', data),
  updateCourse: (id: number, data: any) => request.put(`/admin/learning/courses/${id}`, data),
  deleteCourse: (id: number) => request.delete(`/admin/learning/courses/${id}`),
  chapters: (id: number) => request.get(`/admin/learning/courses/${id}/chapters`),
  chapterDetail: (id: number, chapterId: number) =>
    request.get(`/admin/learning/courses/${id}/chapters/${chapterId}`),
  createChapter: (id: number, data: any) => request.post(`/admin/learning/courses/${id}/chapters`, data),
  updateChapter: (id: number, chapterId: number, data: any) =>
    request.put(`/admin/learning/courses/${id}/chapters/${chapterId}`, data),
  deleteChapter: (id: number, chapterId: number) =>
    request.delete(`/admin/learning/courses/${id}/chapters/${chapterId}`),

  // 视频课程
  videos: (params?: any) => request.get('/admin/learning/videos', { params }),
  createVideo: (data: any) => request.post('/admin/learning/videos', data),
  updateVideo: (id: number, data: any) => request.put(`/admin/learning/videos/${id}`, data),
  deleteVideo: (id: number) => request.delete(`/admin/learning/videos/${id}`)
}
