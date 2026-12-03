import { Tag } from 'antd';

type Sentiment = 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE' | null;

interface SentimentBadgeProps {
  sentiment: Sentiment;
}

/**
 * Badge hiển thị sentiment của review.
 * 
 * @author Trần Xuân Dưỡng (Tuần 8)
 */
export function SentimentBadge({ sentiment }: SentimentBadgeProps) {
  if (!sentiment) {
    return <Tag color="default">Chưa phân tích</Tag>;
  }

  const config = {
    POSITIVE: {
      color: 'success',
      icon: '😊',
      label: 'Tích cực'
    },
    NEUTRAL: {
      color: 'warning',
      icon: '😐',
      label: 'Trung bình'
    },
    NEGATIVE: {
      color: 'error',
      icon: '😞',
      label: 'Tiêu cực'
    }
  };

  const { color, icon, label } = config[sentiment];

  return (
    <Tag color={color} className="font-medium">
      <span className="mr-1">{icon}</span>
      {label}
    </Tag>
  );
}
