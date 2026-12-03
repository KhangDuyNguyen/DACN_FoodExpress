import { Card, Progress, Select, Spin, Tag } from 'antd';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';

interface ReviewInsights {
  restaurantId: number;
  period: { from: string; to: string };
  totalReviews: number;
  analyzedReviews: number;
  sentimentDistribution: {
    positive: number;
    neutral: number;
    negative: number;
  };
  sentimentPercentage: {
    positive: number;
    neutral: number;
    negative: number;
  };
  topKeywords: Array<{
    keyword: string;
    count: number;
  }>;
}

interface ReviewInsightsCardProps {
  restaurantId: number;
}

/**
 * Card hiển thị insights về sentiment của reviews.
 * 
 * @author Trần Xuân Dưỡng (Tuần 8)
 */
export function ReviewInsightsCard({ restaurantId }: ReviewInsightsCardProps) {
  const [dateRange, setDateRange] = useState('30d');

  const { data: insights, isLoading } = useQuery<ReviewInsights>({
    queryKey: ['review-insights', restaurantId, dateRange],
    queryFn: async () => {
      const params = new URLSearchParams();
      
      const now = new Date();
      const daysAgo = dateRange === '7d' ? 7 : dateRange === '30d' ? 30 : 90;
      const from = new Date(now);
      from.setDate(from.getDate() - daysAgo);
      
      params.append('from', from.toISOString().split('T')[0]);
      params.append('to', now.toISOString().split('T')[0]);

      const response = await fetch(
        `/api/merchant/restaurants/${restaurantId}/review-insights?${params}`,
        {
          headers: {
            'Authorization': `Bearer ${localStorage.getItem('token')}`
          }
        }
      );

      if (!response.ok) throw new Error('Failed to fetch insights');
      return response.json();
    }
  });

  if (isLoading) {
    return (
      <Card>
        <div className="flex justify-center items-center h-48">
          <Spin size="large" />
        </div>
      </Card>
    );
  }

  if (!insights || insights.totalReviews === 0) {
    return (
      <Card>
        <div className="text-center text-gray-500 py-8">
          Chưa có đánh giá nào
        </div>
      </Card>
    );
  }

  const { sentimentDistribution, sentimentPercentage, topKeywords } = insights;

  return (
    <Card
      title={
        <div className="flex justify-between items-center">
          <span>📊 Phân tích cảm xúc đánh giá</span>
          <Select
            value={dateRange}
            onChange={setDateRange}
            options={[
              { label: '7 ngày', value: '7d' },
              { label: '30 ngày', value: '30d' },
              { label: '90 ngày', value: '90d' }
            ]}
            className="w-32"
          />
        </div>
      }
      className="mb-6"
    >
      <div className="space-y-4">
        {/* Sentiment bars */}
        <div className="space-y-3">
          <div>
            <div className="flex justify-between items-center mb-1">
              <span className="text-sm font-medium">
                😊 Tích cực
              </span>
              <span className="text-sm text-gray-600">
                {sentimentDistribution.positive} ({sentimentPercentage.positive.toFixed(1)}%)
              </span>
            </div>
            <Progress
              percent={sentimentPercentage.positive}
              strokeColor="#52c41a"
              showInfo={false}
            />
          </div>

          <div>
            <div className="flex justify-between items-center mb-1">
              <span className="text-sm font-medium">
                😐 Trung bình
              </span>
              <span className="text-sm text-gray-600">
                {sentimentDistribution.neutral} ({sentimentPercentage.neutral.toFixed(1)}%)
              </span>
            </div>
            <Progress
              percent={sentimentPercentage.neutral}
              strokeColor="#faad14"
              showInfo={false}
            />
          </div>

          <div>
            <div className="flex justify-between items-center mb-1">
              <span className="text-sm font-medium">
                😞 Tiêu cực
              </span>
              <span className="text-sm text-gray-600">
                {sentimentDistribution.negative} ({sentimentPercentage.negative.toFixed(1)}%)
              </span>
            </div>
            <Progress
              percent={sentimentPercentage.negative}
              strokeColor="#ff4d4f"
              showInfo={false}
            />
          </div>
        </div>

        {/* Top keywords */}
        {topKeywords.length > 0 && (
          <div className="mt-6">
            <h4 className="text-sm font-medium mb-3">🏷️ Từ khóa phổ biến</h4>
            <div className="flex flex-wrap gap-2">
              {topKeywords.map((kw) => (
                <Tag key={kw.keyword} color="blue">
                  {kw.keyword} ({kw.count})
                </Tag>
              ))}
            </div>
          </div>
        )}

        <div className="text-xs text-gray-500 mt-4 pt-4 border-t">
          Tổng {insights.totalReviews} đánh giá • 
          {insights.analyzedReviews} đã phân tích • 
          AI powered by Gemini
        </div>
      </div>
    </Card>
  );
}
