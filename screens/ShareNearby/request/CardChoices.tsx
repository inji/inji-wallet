import {Theme} from '../../../components/ui/styleUtils';
import React from 'react';
import {View} from 'react-native';
import {Checkbox} from '../../../components/ui/checkbox/Checkbox';
import {useTranslation} from 'react-i18next';
import {Text} from '../../../components/ui';
import type {MdocCandidate} from '../../../shared/mdocPresentation/matching';
import {VerificationStatus} from '../../../shared/Utils';
import type {SelectCard} from './types';
import {
  getCardStatus,
  getCardStatusLabel,
  getIssuerLabel,
  hasCardChoices,
} from './requestUtils';
import {IssuerLogo} from './IssuerLogo';

const styles = Theme.ShareNearbyStyles;
const reviewStyles = Theme.ShareNearbyReviewStyles;

export function CardChoices({
  candidates,
  selectedCandidate,
  docType,
  onSelectCard,
}: {
  candidates: MdocCandidate[];
  selectedCandidate?: MdocCandidate;
  docType: string;
  onSelectCard: SelectCard;
}) {
  const {t} = useTranslation('ShareNearby');
  if (!hasCardChoices(candidates)) return null;

  return (
    <View accessibilityRole="radiogroup" style={reviewStyles.gap}>
      <Text weight="semibold" style={styles.body}>
        {t('request.chooseCard')}
      </Text>
      {candidates.map(candidate => {
        const cardMetadata = candidate.vc.vcMetadata;
        const cardStatus = getCardStatus(candidate);
        const statusLabelId = getCardStatusLabel(cardStatus);
        const cardTitle = cardMetadata.credentialType;
        const issuerLabel = getIssuerLabel(candidate);
        const statusLabel = statusLabelId && t(statusLabelId);
        return (
          <Checkbox
            key={cardMetadata.id}
            testId={cardMetadata.id}
            accessibilityLabel={[cardTitle, issuerLabel, statusLabel]
              .filter(Boolean)
              .join(', ')}
            checked={selectedCandidate === candidate}
            size={22}
            checkedColor={Theme.ShareNearbyColors.accent}
            onPress={() => onSelectCard(docType, cardMetadata.id)}
            containerStyle={[
              reviewStyles.checkboxBase,
              styles.card,
              reviewStyles.choice,
              selectedCandidate === candidate && reviewStyles.selectedChoice,
            ]}
            wrapperStyle={reviewStyles.choiceContents}
            title={
              <>
                <IssuerLogo candidate={candidate} />
                <View style={styles.flexible}>
                  <Text weight="semibold" style={reviewStyles.cardTitle}>
                    {cardTitle}
                  </Text>
                  {issuerLabel ? (
                    <Text style={styles.small}>{issuerLabel}</Text>
                  ) : null}
                  {!!statusLabel && (
                    <Text
                      style={[
                        styles.small,
                        cardStatus === VerificationStatus.EXPIRED &&
                          reviewStyles.expiredText,
                      ]}>
                      {statusLabel}
                    </Text>
                  )}
                </View>
              </>
            }
          />
        );
      })}
    </View>
  );
}
