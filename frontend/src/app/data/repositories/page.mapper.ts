import { Page } from '../../core/models/wallet.models';
import { PageEntity } from '../../domain/shared/page.entity';

export function toPageEntity<TDto, TEntity>(
  dto: Page<TDto>,
  mapItem: (item: TDto) => TEntity,
): PageEntity<TEntity> {
  return {
    items: dto.items.map(mapItem),
    page: dto.page,
    size: dto.size,
    totalElements: dto.totalElements,
    totalPages: dto.totalPages,
  };
}
